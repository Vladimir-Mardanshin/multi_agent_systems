import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;
import jade.util.Logger;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;

public class CalculatorAgent extends Agent {

    private final Logger logger = Logger.getMyLogger(CalculatorAgent.class.getName());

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

                if (msg != null) {
                    if (msg.getPerformative() == ACLMessage.REQUEST &&
                            "sum".equals(msg.getLanguage())) {

                        String content = msg.getContent();
                        logger.info(getLocalName() + ": получил задачку " + content + ". Считает...");

                        try {
                            String[] parts = content.split(",");
                            int a = Integer.parseInt(parts[0].trim());
                            int b = Integer.parseInt(parts[1].trim());

                            int result = 0;
                            for (int i = a; i <= b; i++) {
                                result += i;
                            }

                            ACLMessage reply = msg.createReply();
                            reply.setPerformative(ACLMessage.CONFIRM);
                            reply.setLanguage("sum");
                            reply.setContent(String.valueOf(result));

                            send(reply);
                            logger.info(getLocalName() + ": готово! Ответ отправлен - " + result);
                        } catch (Exception e) {
                            logger.warning(getLocalName() + ": я вообще считать не умею...: " + content);
                        }
                    } else {
                        logger.info(getLocalName() + ": сообщение не по теме. Притворяюсь, что не видел.");
                    }
                } else {
                    block();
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
    }
}
