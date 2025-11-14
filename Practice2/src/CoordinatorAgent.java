import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;
import jade.util.Logger;

import java.util.ArrayList;
import java.util.List;

public class CoordinatorAgent extends Agent {

    private final Logger logger = Logger.getMyLogger(CoordinatorAgent.class.getName());
    private final List<AID> workers = new ArrayList<>();

    @Override
    protected void setup() {
        logger.info("Координатор " + getLocalName() + " приступил к руководству");

        Object[] args = getArguments();
        if (args != null) {
            for (Object arg : args) {
                String name = arg.toString().trim();
                if (!name.isEmpty()) {
                    workers.add(new AID(name, AID.ISLOCALNAME));
                }
            }
        }

        if (workers.isEmpty()) {
            logger.warning("Координатор: мне тут работать не с кем...");
        } else {
            logger.info("Координатор: работники на местах: " + workers);
        }

        addBehaviour(new CoordinatorBehaviour(this, workers));
    }
}
