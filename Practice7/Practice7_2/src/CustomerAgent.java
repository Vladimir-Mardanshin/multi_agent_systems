import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.TickerBehaviour;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import jade.util.Logger;

public class CustomerAgent extends Agent {

    private final Logger logger = Logger.getMyLogger(CustomerAgent.class.getName());
    private int taskCounter = 0;

    @Override
    protected void setup() {
        logger.info("Заказчик " + getLocalName() + " запущен");

        addBehaviour(new TickerBehaviour(this, 10000) {
            @Override
            protected void onTick() {
                AID coordinator = findCoordinator();
                if (coordinator == null) {
                    logger.warning(getLocalName()
                            + ": координатор в DF не найден, жду следующего тика");
                    return;
                }

                String range;
                if (taskCounter == 0) {
                    range = "1,100000000";
                } else if (taskCounter == 1) {
                    range = "1,50000000";
                } else {
                    range = "1,1000000";
                }

                logger.info(getLocalName()
                        + ": нашёл координатора " + coordinator.getLocalName()
                        + ", отправляю запрос на суммирование диапазона " + range);

                ACLMessage req = new ACLMessage(ACLMessage.REQUEST);
                req.setLanguage("sum");
                req.setConversationId("global-sum");
                req.setContent(range);
                req.addReceiver(coordinator);
                send(req);

                MessageTemplate mt = MessageTemplate.and(
                        MessageTemplate.MatchPerformative(ACLMessage.CONFIRM),
                        MessageTemplate.and(
                                MessageTemplate.MatchLanguage("sum"),
                                MessageTemplate.MatchConversationId("global-sum")
                        )
                );

                ACLMessage reply = blockingReceive(mt, 20000);
                if (reply == null) {
                    logger.warning(getLocalName()
                            + ": не дождался ответа от координатора " + coordinator.getLocalName());
                    return;
                }

                logger.info(getLocalName()
                        + ": получил результат от " + reply.getSender().getLocalName()
                        + " = " + reply.getContent());

                if (taskCounter == 0) {
                    logger.info(getLocalName()
                            + ": отправляю координатору " + coordinator.getLocalName()
                            + " команду kill для проверки перевыборов");
                    ACLMessage kill = new ACLMessage(ACLMessage.REQUEST);
                    kill.setLanguage("control");
                    kill.setConversationId("control");
                    kill.setContent("kill");
                    kill.addReceiver(coordinator);
                    send(kill);
                }

                taskCounter++;
            }
        });
    }

    private AID findCoordinator() {
        try {
            DFAgentDescription template = new DFAgentDescription();
            ServiceDescription sd = new ServiceDescription();
            sd.setType("coordinator");
            template.addServices(sd);

            DFAgentDescription[] result = DFService.search(this, template);
            if (result != null && result.length > 0) {
                return result[0].getName();
            }
        } catch (FIPAException e) {
            logger.severe(getLocalName()
                    + ": ошибка поиска координатора в DF: " + e.getMessage());
        }
        return null;
    }
}
