import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.OneShotBehaviour;
import jade.core.behaviours.ThreadedBehaviourFactory;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.lang.acl.ACLMessage;
import jade.util.Logger;


public class CalculatorAgent extends Agent {

    private final Logger logger = Logger.getMyLogger(CalculatorAgent.class.getName());
    private final ThreadedBehaviourFactory tbf = new ThreadedBehaviourFactory();

    @Override
    protected void setup() {
        logger.info("Калькулятор " + getLocalName() + " вышел на смену");

        try {
            DFAgentDescription dfd = new DFAgentDescription();
            dfd.setName(getAID());

            ServiceDescription sd = new ServiceDescription();
            sd.setType("calculator");
            sd.setName("sum-calculator");

            dfd.addServices(sd);

            DFService.register(this, dfd);
            logger.info(getLocalName() + ": зарегистрировался в DF как calculator");
        } catch (FIPAException e) {
            logger.severe(getLocalName() + ": ошибка регистрации в DF: " + e.getMessage());
        }

        addBehaviour(new CyclicBehaviour(this) {
            @Override
            public void action() {
                ACLMessage msg = receive();
                if (msg == null) {
                    block();
                    return;
                }

                if (msg.getPerformative() == ACLMessage.REQUEST &&
                        "sum".equals(msg.getLanguage())) {

                    String content = msg.getContent();
                    logger.info(getLocalName() + ": получил задачку " + content + ", запускаю вычисление в отдельном потоке");

                    addBehaviour(tbf.wrap(new OneShotBehaviour(myAgent) {
                        @Override
                        public void action() {
                            try {
                                String[] parts = content.split(",");
                                int a = Integer.parseInt(parts[0].trim());
                                int b = Integer.parseInt(parts[1].trim());

                                long result = 0;
                                for (int i = a; i <= b; i++) {
                                    result += i;
                                }

                                ACLMessage reply = msg.createReply();
                                reply.setPerformative(ACLMessage.CONFIRM);
                                reply.setLanguage("sum");
                                reply.setContent(String.valueOf(result));

                                myAgent.send(reply);
                                logger.info(getLocalName() + ": вычисление завершено, результат отправлен координатору");
                            } catch (Exception e) {
                                logger.warning(getLocalName() + ": ошибка вычисления для задачки " + content);
                            }
                        }
                    }));
                } else {
                    logger.info(getLocalName() + ": сообщение не по теме. Игнорирую.");
                }
            }
        });
    }

    @Override
    protected void takeDown() {
        try {
            DFService.deregister(this);
            logger.info(getLocalName() + ": снялся с регистрации в DF");
        } catch (FIPAException e) {
            logger.severe(getLocalName() + ": ошибка снятия регистрации в DF: " + e.getMessage());
        }
        tbf.interrupt();
    }
}
