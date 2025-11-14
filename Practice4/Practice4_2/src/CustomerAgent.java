import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.OneShotBehaviour;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;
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
                    Thread.sleep(4000);
                } catch (InterruptedException ignored) {
                }

                ACLMessage req1 = new ACLMessage(ACLMessage.REQUEST);
                req1.setLanguage("sum");
                req1.setContent("1,100000000");
                req1.addReceiver(new AID("coord1", AID.ISLOCALNAME));
                myAgent.send(req1);
                logger.info(getLocalName() + ": отправил запрос coord1 1..100000000");

                ACLMessage req2 = new ACLMessage(ACLMessage.REQUEST);
                req2.setLanguage("sum");
                req2.setContent("1,120000000");
                req2.addReceiver(new AID("coord2", AID.ISLOCALNAME));
                myAgent.send(req2);
                logger.info(getLocalName() + ": отправил запрос coord2 1..120000000");
            }
        });

        addBehaviour(new CyclicBehaviour(this) {
            @Override
            public void action() {
                ACLMessage msg = receive();
                if (msg == null) {
                    block();
                    return;
                }

                if ("sum".equals(msg.getLanguage())) {
                    if (msg.getPerformative() == ACLMessage.CONFIRM) {
                        logger.info(getLocalName() + ": получил CONFIRM от "
                                + msg.getSender().getLocalName()
                                + " результат = " + msg.getContent());
                    } else if (msg.getPerformative() == ACLMessage.REFUSE) {
                        logger.info(getLocalName() + ": получил REFUSE от "
                                + msg.getSender().getLocalName()
                                + " текст: " + msg.getContent());
                    } else if (msg.getPerformative() == ACLMessage.DISCONFIRM) {
                        logger.info(getLocalName() + ": получил DISCONFIRM от "
                                + msg.getSender().getLocalName()
                                + " текст: " + msg.getContent());
                    } else {
                        logger.info(getLocalName() + ": получил сообщение от "
                                + msg.getSender().getLocalName()
                                + " : " + msg);
                    }
                } else {
                    logger.info(getLocalName() + ": сообщение с другим языком: " + msg);
                }
            }
        });
    }
}
