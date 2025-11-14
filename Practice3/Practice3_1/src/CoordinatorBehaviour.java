import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;
import jade.util.Logger;

import java.util.List;

public class CoordinatorBehaviour extends CyclicBehaviour {

    private final Logger logger = Logger.getMyLogger(CoordinatorBehaviour.class.getName());
    private final List<AID> workers;

    private boolean busy = false;
    private ACLMessage originalRequest;
    private int pendingResponses = 0;
    private int totalSum = 0;

    public CoordinatorBehaviour(Agent a, List<AID> workers) {
        super(a);
        this.workers = workers;
    }

    @Override
    public void action() {
        if (!busy) {
            ACLMessage msg = myAgent.receive();

            if (msg != null) {
                if (msg.getPerformative() == ACLMessage.REQUEST &&
                        "sum".equals(msg.getLanguage())) {

                    originalRequest = msg;
                    logger.info("Получен запрос от " + msg.getSender().getLocalName()
                            + ": " + msg.getContent() + ". Что ж, распределяем работу.");

                    try {
                        String[] parts = msg.getContent().split(",");
                        int a = Integer.parseInt(parts[0].trim());
                        int b = Integer.parseInt(parts[1].trim());

                        startDistributedSum(a, b);
                    } catch (Exception e) {
                        logger.warning("Что за диапазон?? " + msg.getContent());
                    }
                } else {
                    logger.info("Сообщение не по делу. Координатор делает вид, что ничего не заметил.");
                }
            } else {
                block();
            }
        } else {
            ACLMessage reply = myAgent.receive();
            if (reply != null) {
                handleWorkerReply(reply);
            } else {
                block();
            }
        }
    }

    private void startDistributedSum(int a, int b) {
        if (workers.isEmpty()) {
            logger.warning("Работников нет (DF пуст), задачу выполнить не могу...");
            return;
        }

        int n = workers.size();
        int totalCount = b - a + 1;
        int base = totalCount / n;
        int remainder = totalCount % n;

        int currentStart = a;

        logger.info("Разбиваю [" + a + ";" + b + "] на " + n + " кусочков");

        for (int i = 0; i < n; i++) {
            int length = base + (i < remainder ? 1 : 0);
            int subA = currentStart;
            int subB = currentStart + length - 1;
            currentStart = subB + 1;

            ACLMessage req = new ACLMessage(ACLMessage.REQUEST);
            req.setLanguage("sum");
            req.setContent(subA + "," + subB);
            req.addReceiver(workers.get(i));

            myAgent.send(req);
            logger.info("Отправил " + workers.get(i).getLocalName()
                    + " работу: [" + subA + ";" + subB + "]. Пусть считает.");
        }

        busy = true;
        pendingResponses = n;
        totalSum = 0;
    }

    private void handleWorkerReply(ACLMessage reply) {
        if (reply.getPerformative() == ACLMessage.CONFIRM &&
                "sum".equals(reply.getLanguage())) {

            try {
                int partSum = Integer.parseInt(reply.getContent().trim());
                logger.info("Получен ответ от " + reply.getSender().getLocalName()
                        + ": " + partSum + ". Молодец, справился.");

                totalSum += partSum;
                pendingResponses--;

                if (pendingResponses == 0) {
                    ACLMessage finalReply = originalRequest.createReply();
                    finalReply.setPerformative(ACLMessage.CONFIRM);
                    finalReply.setLanguage("sum");
                    finalReply.setContent(String.valueOf(totalSum));

                    myAgent.send(finalReply);
                    logger.info("Все вернулись с ответами. Итоговая сумма: " + totalSum
                            + ". Отправляю обратно " + originalRequest.getSender().getLocalName() + ".");

                    busy = false;
                    originalRequest = null;
                    totalSum = 0;
                }
            } catch (Exception e) {
                logger.warning("Ответ не понят: " + reply.getContent());
            }
        } else {
            logger.info("Пришло что-то странное. Координатор такое не принимает.");
        }
    }
}
