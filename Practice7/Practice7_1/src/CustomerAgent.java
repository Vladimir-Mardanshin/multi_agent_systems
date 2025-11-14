import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.OneShotBehaviour;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import jade.util.Logger;

public class CustomerAgent extends Agent {

    private final Logger logger = Logger.getMyLogger(CustomerAgent.class.getName());

    @Override
    protected void setup() {
        logger.info("Заказчик " + getLocalName() + " запущен");

        addBehaviour(new OneShotBehaviour(this) {
            @Override
            public void action() {
                try {
                    Thread.sleep(5000);
                } catch (InterruptedException ignored) {
                }

                AID coordinator = findCoordinator();
                if (coordinator == null) {
                    logger.warning(getLocalName()
                            + ": координатор в DF не найден, завершаю работу");
                    return;
                }

                logger.info(getLocalName()
                        + ": нашёл координатора " + coordinator.getLocalName()
                        + " в DF, отправляю запрос на суммирование");

                ACLMessage req = new ACLMessage(ACLMessage.REQUEST);
                req.setLanguage("sum");
                req.setConversationId("global-sum");
                req.setContent("1,100000000");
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
                            + ": не дождался ответа от координатора");
                } else {
                    logger.info(getLocalName()
                            + ": получил результат от " + reply.getSender().getLocalName()
                            + " = " + reply.getContent());
                }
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
