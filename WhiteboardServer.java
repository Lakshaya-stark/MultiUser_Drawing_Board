import java.io.*;
import java.net.*;
import java.util.*;
public class WhiteboardServer {
    private int port;
    private ServerSocket serverSocket;
    private List<ObjectOutputStream> outputs = Collections.synchronizedList(new ArrayList<>());
    private List<DrawingAction> canvasState = Collections.synchronizedList(new ArrayList<>());
    private Deque<DrawingAction> undoStack = new ArrayDeque<>();
    private Deque<DrawingAction> redoStack = new ArrayDeque<>();

    public WhiteboardServer(int port){ this.port = port; }

    public void start() throws Exception {
        serverSocket = new ServerSocket(port);
        System.out.println("Server started on port " + port);
        while (true) {
            Socket s = serverSocket.accept();
            new Thread(() -> {
                try { handleClient(s); } catch(Exception e){ e.printStackTrace(); }
            }).start();
        }
    }

    private void handleClient(Socket s) throws Exception {
        ObjectOutputStream oos = new ObjectOutputStream(s.getOutputStream());
        ObjectInputStream ois = new ObjectInputStream(s.getInputStream());
        outputs.add(oos);
        Message m0 = new Message(Message.Type.NOTIFICATION);
        m0.setText("A user connected");
        broadcast(m0);
        sendCanvasSync(oos);
        try {
            while (true) {
                Object obj = ois.readObject();
                if (!(obj instanceof Message)) continue;
                Message msg = (Message)obj;
                switch (msg.getType()) {
                    case CHAT:
                        broadcast(msg);
                        break;
                    case DRAW:
                        DrawingAction da = msg.getDrawingAction();
                        if (da.getKind() == DrawingAction.Kind.CLEAR) {
                            canvasState.clear();
                            undoStack.clear();
                            redoStack.clear();
                            broadcastCanvasSync();
                        } else {
                            canvasState.add(da);
                            undoStack.push(da);
                            redoStack.clear();
                            broadcast(msg);
                        }
                        break;
                    case COMMAND:
                        handleCommand(msg);
                        break;
                    default:
                        break;
                }
            }
        } catch (Exception ex) {
            outputs.remove(oos);
            Message disc = new Message(Message.Type.NOTIFICATION);
            disc.setText("A user disconnected");
            broadcast(disc);
            try { s.close(); } catch(Exception e){}
        }
    }

    private void handleCommand(Message msg) {
        String cmd = msg.getCommand();
        if ("UNDO".equalsIgnoreCase(cmd)) {
            if (!undoStack.isEmpty()) {
                DrawingAction last = undoStack.pop();
                redoStack.push(last);
                canvasState.remove(last);
                broadcastCanvasSync();
            }
        } else if ("REDO".equalsIgnoreCase(cmd)) {
            if (!redoStack.isEmpty()) {
                DrawingAction r = redoStack.pop();
                undoStack.push(r);
                canvasState.add(r);
                broadcastCanvasSync();
            }
        } else if ("CLEAR".equalsIgnoreCase(cmd)) {
            canvasState.clear();
            undoStack.clear();
            redoStack.clear();
            DrawingAction clearMarker = new DrawingAction();
            clearMarker.setKind(DrawingAction.Kind.CLEAR);
            Message mm = new Message(Message.Type.DRAW);
            mm.setDrawingAction(clearMarker);
            broadcast(mm);
            broadcastCanvasSync();
        }
    }

    private void broadcast(Message m) {
        synchronized(outputs) {
            Iterator<ObjectOutputStream> it = outputs.iterator();
            while (it.hasNext()) {
                try {
                    ObjectOutputStream oos = it.next();
                    oos.writeObject(m);
                    oos.flush();
                } catch(Exception e) {
                    it.remove();
                }
            }
        }
    }

    private void sendCanvasSync(ObjectOutputStream oos) {
        try {
            Message sync = new Message(Message.Type.CANVAS_SYNC);
            sync.setCanvasSnapshot(new ArrayList<>(canvasState));
            oos.writeObject(sync);
            oos.flush();
        } catch(Exception e){}
    }

    private void broadcastCanvasSync() {
        Message sync = new Message(Message.Type.CANVAS_SYNC);
        sync.setCanvasSnapshot(new ArrayList<>(canvasState));
        broadcast(sync);
    }

    public static void main(String[] args) throws Exception {
        int port = 9000;
        WhiteboardServer server = new WhiteboardServer(port);
        server.start();
    }
}
