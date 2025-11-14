import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;
import jade.util.Logger;

public class CalculatorAgent extends Agent {

    private final Logger logger = Logger.getMyLogger(CalculatorAgent.class.getName());

    @Override
    protected void setup() {
        logger.info("Калькулятор " + getLocalName() + " вышел на смену");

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
}
