import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;
import jade.util.Logger;

import java.util.*;

public class GraphNodeBehaviour extends CyclicBehaviour {

    private final Logger logger = Logger.getMyLogger(GraphNodeBehaviour.class.getName());
    private final List<AID> neighbours;

    private final Map<String, ACLMessage> pendingRequests = new HashMap<>();

    public GraphNodeBehaviour(Agent a, List<AID> neighbours) {
        super(a);
        this.neighbours = neighbours;
    }

    @Override
    public void action() {
        ACLMessage msg = myAgent.receive();
        if (msg == null) {
            block();
            return;
        }

        String lang = msg.getLanguage();
        if (!"route".equals(lang)) {
            return;
        }

        String content = msg.getContent();

        if (msg.getPerformative() == ACLMessage.REQUEST && !content.contains("|")) {
            handleExternalRequest(msg);
        } else {
            handleInternalMessage(msg);
        }
    }

    private void handleExternalRequest(ACLMessage msg) {
        String targetName = msg.getContent().trim();
        String originName = myAgent.getLocalName();

        logger.info(originName + ": получен внешний запрос на маршрут до " + targetName);

        String requestId = UUID.randomUUID().toString();
        pendingRequests.put(requestId, msg);

        if (originName.equals(targetName)) {
            ACLMessage reply = msg.createReply();
            reply.setPerformative(ACLMessage.CONFIRM);
            reply.setLanguage("route");
            reply.setContent(originName);
            myAgent.send(reply);
            pendingRequests.remove(requestId);
            logger.info(originName + ": целевой узел — это я сам, отправлен маршрут длины 1");
            return;
        }

        if (neighbours.isEmpty()) {
            ACLMessage reply = msg.createReply();
            reply.setPerformative(ACLMessage.DISCONFIRM);
            reply.setLanguage("route");
            reply.setContent("Маршрут до " + targetName + " не найден (нет соседей)");
            myAgent.send(reply);
            pendingRequests.remove(requestId);
            logger.info(originName + ": у меня нет соседей, маршрут построить невозможно");
            return;
        }

        List<String> visited = new ArrayList<>();
        visited.add(originName);

        List<String> stack = new ArrayList<>();
        stack.add(originName);

        AID firstNeighbour = neighbours.get(0);
        String firstName = firstNeighbour.getLocalName();
        visited.add(firstName);
        stack.add(firstName);

        String visitedStr = String.join(",", visited);
        String stackStr = String.join(",", stack);

        ACLMessage searchMsg = new ACLMessage(ACLMessage.REQUEST);
        searchMsg.setLanguage("route");
        searchMsg.setContent("SEARCH|" + requestId + "|" + originName + "|" + targetName + "|" + visitedStr + "|" + stackStr);
        searchMsg.addReceiver(firstNeighbour);

        myAgent.send(searchMsg);
        logger.info(originName + ": запускаю поиск к " + targetName + " через соседа " + firstName);
    }

    private void handleInternalMessage(ACLMessage msg) {
        String content = msg.getContent();
        String[] parts = content.split("\\|", -1);
        if (parts.length < 5) {
            logger.warning(myAgent.getLocalName() + ": странное внутреннее сообщение: " + content);
            return;
        }

        String type = parts[0];
        String requestId = parts[1];
        String originName = parts[2];
        String targetName = parts[3];

        String currentName = myAgent.getLocalName();

        if ("SEARCH".equals(type)) {
            if (parts.length < 6) {
                logger.warning(currentName + ": не хватает полей для SEARCH: " + content);
                return;
            }
            String visitedStr = parts[4];
            String stackStr = parts[5];

            List<String> visited = new ArrayList<>();
            if (!visitedStr.isEmpty()) {
                visited.addAll(Arrays.asList(visitedStr.split(",")));
            }

            List<String> stack = new ArrayList<>();
            if (!stackStr.isEmpty()) {
                stack.addAll(Arrays.asList(stackStr.split(",")));
            }

            handleSearchMessage(requestId, originName, targetName, visited, stack);
        } else if ("FOUND".equals(type)) {
            String pathStr = parts[4];
            List<String> path = new ArrayList<>();
            if (!pathStr.isEmpty()) {
                path.addAll(Arrays.asList(pathStr.split(",")));
            }
            handleFoundMessage(requestId, originName, targetName, path);
        } else {
            logger.info(currentName + ": неизвестный тип сообщения " + type);
        }
    }

    private void handleSearchMessage(String requestId,
                                     String originName,
                                     String targetName,
                                     List<String> visited,
                                     List<String> stack) {

        String currentName = myAgent.getLocalName();
        logger.info(currentName + ": обработка SEARCH для " + targetName + ", origin=" + originName);

        if (stack.isEmpty() || !currentName.equals(stack.get(stack.size() - 1))) {
            if (!stack.contains(currentName)) {
                stack.add(currentName);
            } else {
                stack.remove(currentName);
                stack.add(currentName);
            }
        }

        if (currentName.equals(targetName)) {
            logger.info(currentName + ": я и есть целевой узел " + targetName);

            if (currentName.equals(originName)) {
                ACLMessage original = pendingRequests.remove(requestId);
                if (original != null) {
                    ACLMessage reply = original.createReply();
                    reply.setPerformative(ACLMessage.CONFIRM);
                    reply.setLanguage("route");
                    String route = String.join("\n", stack);
                    reply.setContent(route);
                    myAgent.send(reply);
                    logger.info(currentName + ": отправил маршрут обратно клиенту:\n" + route);
                }
            } else {
                if (stack.size() < 2) {
                    logger.warning(currentName + ": стек слишком короткий для отката FOUND");
                    return;
                }
                String prevName = stack.get(stack.size() - 2);
                ACLMessage foundMsg = new ACLMessage(ACLMessage.INFORM);
                foundMsg.setLanguage("route");
                String pathStr = String.join(",", stack);
                foundMsg.setContent("FOUND|" + requestId + "|" + originName + "|" + targetName + "|" + pathStr);
                foundMsg.addReceiver(new AID(prevName, AID.ISLOCALNAME));
                myAgent.send(foundMsg);
                logger.info(currentName + ": отправил FOUND назад к " + prevName);
            }
            return;
        }

        Set<String> visitedSet = new HashSet<>(visited);
        boolean forwarded = false;

        for (AID neighbour : neighbours) {
            String nbName = neighbour.getLocalName();
            if (!visitedSet.contains(nbName)) {
                visited.add(nbName);
                List<String> newVisited = new ArrayList<>(visited);

                List<String> newStack = new ArrayList<>(stack);
                newStack.add(nbName);

                String visitedStr = String.join(",", newVisited);
                String stackStr = String.join(",", newStack);

                ACLMessage fwd = new ACLMessage(ACLMessage.REQUEST);
                fwd.setLanguage("route");
                fwd.setContent("SEARCH|" + requestId + "|" + originName + "|" + targetName + "|" + visitedStr + "|" + stackStr);
                fwd.addReceiver(neighbour);
                myAgent.send(fwd);

                logger.info(currentName + ": продолжаю поиск через соседа " + nbName);
                forwarded = true;
                break;
            }
        }

        if (forwarded) {
            return;
        }

        logger.info(currentName + ": тупик, возвращаюсь назад");

        if (currentName.equals(originName)) {
            ACLMessage original = pendingRequests.remove(requestId);
            if (original != null) {
                ACLMessage reply = original.createReply();
                reply.setPerformative(ACLMessage.DISCONFIRM);
                reply.setLanguage("route");
                reply.setContent("Маршрут до " + targetName + " не найден");
                myAgent.send(reply);
                logger.info(currentName + ": маршрут до " + targetName + " не найден, отправлен DISCONFIRM");
            }
        } else {
            if (stack.isEmpty()) {
                logger.warning(currentName + ": стек пуст при откате");
                return;
            }

            stack.remove(stack.size() - 1);
            if (stack.isEmpty()) {
                logger.warning(currentName + ": стек опустел при откате");
                return;
            }

            String prevName = stack.get(stack.size() - 1);
            String visitedStr = String.join(",", visited);
            String stackStr = String.join(",", stack);

            ACLMessage back = new ACLMessage(ACLMessage.REQUEST);
            back.setLanguage("route");
            back.setContent("SEARCH|" + requestId + "|" + originName + "|" + targetName + "|" + visitedStr + "|" + stackStr);
            back.addReceiver(new AID(prevName, AID.ISLOCALNAME));
            myAgent.send(back);

            logger.info(currentName + ": откатился назад к " + prevName);
        }
    }

    private void handleFoundMessage(String requestId,
                                    String originName,
                                    String targetName,
                                    List<String> path) {

        String currentName = myAgent.getLocalName();
        logger.info(currentName + ": обработка FOUND для " + targetName);

        if (currentName.equals(originName)) {
            ACLMessage original = pendingRequests.remove(requestId);
            if (original != null) {
                ACLMessage reply = original.createReply();
                reply.setPerformative(ACLMessage.CONFIRM);
                reply.setLanguage("route");
                String route = String.join("\n", path);
                reply.setContent(route);
                myAgent.send(reply);
                logger.info(currentName + ": отправил маршрут клиенту:\n" + route);
            } else {
                logger.warning(currentName + ": не найден исходный запрос для id=" + requestId);
            }
        } else {
            int idx = path.indexOf(currentName);
            if (idx <= 0) {
                logger.warning(currentName + ": не могу найти себя в пути FOUND");
                return;
            }

            String prevName = path.get(idx - 1);
            ACLMessage fwd = new ACLMessage(ACLMessage.INFORM);
            fwd.setLanguage("route");
            String pathStr = String.join(",", path);
            fwd.setContent("FOUND|" + requestId + "|" + originName + "|" + targetName + "|" + pathStr);
            fwd.addReceiver(new AID(prevName, AID.ISLOCALNAME));
            myAgent.send(fwd);

            logger.info(currentName + ": переслал FOUND дальше назад к " + prevName);
        }
    }
}
