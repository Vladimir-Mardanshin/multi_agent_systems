import jade.core.AID;
import jade.core.Agent;
import jade.util.Logger;

import java.util.ArrayList;
import java.util.List;

public class GraphNodeAgent extends Agent {

    private final Logger logger = Logger.getMyLogger(GraphNodeAgent.class.getName());
    private final List<AID> neighbours = new ArrayList<>();

    @Override
    protected void setup() {
        logger.info("Узел " + getLocalName() + " запущен");

        Object[] args = getArguments();
        if (args != null) {
            for (Object arg : args) {
                String name = arg.toString().trim();
                if (!name.isEmpty()) {
                    neighbours.add(new AID(name, AID.ISLOCALNAME));
                }
            }
        }

        if (neighbours.isEmpty()) {
            logger.info("Узел " + getLocalName() + ": я живу в частном доме (у меня нет соседей)");
        } else {
            logger.info("Узел " + getLocalName() + ": я живу в панельке (у меня есть соседи): " + neighbours);
        }

        addBehaviour(new GraphNodeBehaviour(this, neighbours));
    }
}
