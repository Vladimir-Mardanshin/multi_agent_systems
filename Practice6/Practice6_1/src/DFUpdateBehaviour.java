import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.TickerBehaviour;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.util.Logger;

import java.util.List;

public class DFUpdateBehaviour extends TickerBehaviour {

    private final Logger logger = Logger.getMyLogger(DFUpdateBehaviour.class.getName());
    private final List<AID> workers;

    public DFUpdateBehaviour(Agent a, List<AID> workers, long period) {
        super(a, period);
        this.workers = workers;
    }

    @Override
    protected void onTick() {
        try {
            DFAgentDescription template = new DFAgentDescription();
            ServiceDescription sd = new ServiceDescription();
            sd.setType("calculator");
            template.addServices(sd);

            DFAgentDescription[] result = DFService.search(myAgent, template);

            workers.clear();
            for (DFAgentDescription d : result) {
                workers.add(d.getName());
            }

            logger.info("Обновлён список работников из DF: " + workers);
        } catch (FIPAException e) {
            logger.warning("Ошибка при поиске в DF: " + e.getMessage());
        }
    }
}
