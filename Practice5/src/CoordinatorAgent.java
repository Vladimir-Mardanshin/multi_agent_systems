import jade.core.AID;
import jade.core.Agent;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import jade.proto.ContractNetResponder;
import jade.util.Logger;

import java.util.ArrayList;
import java.util.List;

public class CoordinatorAgent extends Agent {

    private final Logger logger = Logger.getMyLogger(CoordinatorAgent.class.getName());
    private final List<AID> workers = new ArrayList<>();

    @Override
    protected void setup() {
        logger.info("Координатор " + getLocalName() + " приступил к руководству");

        try {
            DFAgentDescription dfd = new DFAgentDescription();
            dfd.setName(getAID());

            ServiceDescription sd = new ServiceDescription();
            sd.setType("coordinator");
            sd.setName("sum-coordinator");

            dfd.addServices(sd);

            DFService.register(this, dfd);
            logger.info(getLocalName() + ": зарегистрировался в DF как coordinator");
        } catch (FIPAException e) {
            logger.severe(getLocalName() + ": ошибка регистрации в DF: " + e.getMessage());
        }

        addBehaviour(new DFUpdateBehaviour(this, workers, 3000));

        MessageTemplate mt = MessageTemplate.and(
                MessageTemplate.MatchPerformative(ACLMessage.CFP),
                MessageTemplate.MatchLanguage("sum")
        );

        addBehaviour(new ContractNetResponder(this, mt) {
            @Override
            protected ACLMessage handleCfp(ACLMessage cfp) {
                logger.info("Координатор " + getLocalName() + ": получил CFP от "
                        + cfp.getSender().getLocalName() + " содержимое: " + cfp.getContent());
                ACLMessage reply = cfp.createReply();
                reply.setLanguage("sum");
                if (workers.isEmpty()) {
                    reply.setPerformative(ACLMessage.REFUSE);
                    reply.setContent("Нет работников");
                    logger.info("Координатор " + getLocalName() + ": отвечаю REFUSE, нет работников");
                } else {
                    reply.setPerformative(ACLMessage.PROPOSE);
                    reply.setContent("Готов выполнить");
                    logger.info("Координатор " + getLocalName() + ": отправляю PROPOSE");
                }
                return reply;
            }

            @Override
            protected ACLMessage handleAcceptProposal(ACLMessage cfp, ACLMessage propose, ACLMessage accept) {
                logger.info("Координатор " + getLocalName() + ": мой PROPOSE принят, выполняю задачу " + cfp.getContent());
                long total = 0L;
                try {
                    String[] parts = cfp.getContent().split(",");
                    int a = Integer.parseInt(parts[0].trim());
                    int b = Integer.parseInt(parts[1].trim());
                    total = distributedSum(a, b);
                } catch (Exception e) {
                    logger.severe("Координатор " + getLocalName() + ": ошибка разбора диапазона " + cfp.getContent());
                }
                ACLMessage inform = accept.createReply();
                inform.setPerformative(ACLMessage.INFORM);
                inform.setLanguage("sum");
                inform.setContent(String.valueOf(total));
                logger.info("Координатор " + getLocalName() + ": задача выполнена, отправляю результат " + total);
                return inform;
            }

            @Override
            protected void handleRejectProposal(ACLMessage cfp, ACLMessage propose, ACLMessage reject) {
                logger.info("Координатор " + getLocalName() + ": мой PROPOSE отклонён заказчиком "
                        + reject.getSender().getLocalName());
            }
        });
    }

    private long distributedSum(int a, int b) {
        if (workers.isEmpty()) {
            return 0L;
        }

        int n = workers.size();
        int totalCount = b - a + 1;
        int base = totalCount / n;
        int remainder = totalCount % n;

        int currentStart = a;

        logger.info("Координатор " + getLocalName()
                + ": разбиваю [" + a + ";" + b + "] на " + n + " кусочков");

        for (int i = 0; i < n; i++) {
            int length = base + (i < remainder ? 1 : 0);
            int subA = currentStart;
            int subB = currentStart + length - 1;
            currentStart = subB + 1;

            ACLMessage req = new ACLMessage(ACLMessage.REQUEST);
            req.setLanguage("sum");
            req.setContent(subA + "," + subB);
            req.addReceiver(workers.get(i));

            send(req);
            logger.info("Координатор " + getLocalName()
                    + ": отправил " + workers.get(i).getLocalName()
                    + " работу [" + subA + ";" + subB + "]");
        }

        int pending = n;
        long total = 0L;

        MessageTemplate mt = MessageTemplate.and(
                MessageTemplate.MatchPerformative(ACLMessage.CONFIRM),
                MessageTemplate.MatchLanguage("sum")
        );

        while (pending > 0) {
            ACLMessage msg = blockingReceive(mt);
            if (msg != null) {
                try {
                    long part = Long.parseLong(msg.getContent().trim());
                    total += part;
                    pending--;
                    logger.info("Координатор " + getLocalName()
                            + ": получил ответ от " + msg.getSender().getLocalName()
                            + " = " + part + ", осталось " + pending);
                } catch (Exception e) {
                    logger.warning("Координатор " + getLocalName()
                            + ": не удалось распарсить ответ " + msg.getContent());
                }
            }
        }

        return total;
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
