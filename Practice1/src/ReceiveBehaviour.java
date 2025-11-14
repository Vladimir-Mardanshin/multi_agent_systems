import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;
import jade.util.Logger;

public class ReceiveBehaviour extends CyclicBehaviour {

    private final Logger logger = Logger.getMyLogger(ReceiveBehaviour.class.getName());

    public ReceiveBehaviour(Agent agent) {
        super(agent);
    }

    @Override
    public void action() {
        ACLMessage msg = getAgent().receive();

        if (msg != null) {
            String performative = ACLMessage.getPerformative(msg.getPerformative());
            String sender = msg.getSender() != null ? msg.getSender().getLocalName() : "unknown";
            String content = msg.getContent();

            logger.info("Получено сообщение от: " + sender);
            logger.info("Содержимое: " + content);
        } else {
            block();
        }
    }
}
