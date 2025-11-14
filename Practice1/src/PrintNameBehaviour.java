import jade.core.Agent;
import jade.core.behaviours.Behaviour;
import jade.util.Logger;

public class PrintNameBehaviour extends Behaviour {

    private final Logger logger = Logger.getMyLogger(PrintNameBehaviour.class.getName());
    private boolean finished = false;

    public PrintNameBehaviour(Agent agent) {
        super(agent);
    }

    @Override
    public void action() {
        logger.info("Я агент (007) и имя мне: " + getAgent().getLocalName());
        finished = true;
    }

    @Override
    public boolean done() {
        return finished;
    }
}
