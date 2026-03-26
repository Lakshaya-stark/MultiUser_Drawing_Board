import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Ellipse2D;
import java.io.*;
import java.net.*;
import java.util.List;
import java.util.*;
public class WhiteboardClient {
    private String host;
    private int port;
    private Socket socket;
    private ObjectOutputStream oos;
    private ObjectInputStream ois;
    private JFrame frame;
    private JTextArea chatArea;
    private JTextField chatInput;
    private DrawingCanvas canvas;
    private String name = "User" + new Random().nextInt(999);
    private JComboBox<String> toolBox;
    private JComboBox<String> colorBox;
    private JButton undoBtn, redoBtn, clearBtn;

    public WhiteboardClient(String host,int port){ this.host=host; this.port=port; }

    public void start() throws Exception {
        socket = new Socket(host, port);
        oos = new ObjectOutputStream(socket.getOutputStream());
        ois = new ObjectInputStream(socket.getInputStream());
        SwingUtilities.invokeLater(() -> buildGui());
        new Thread(this::listen).start();
    }

    private void buildGui() {
        frame = new JFrame("Whiteboard - " + name);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(1000,700);
        canvas = new DrawingCanvas();
        JPanel right = new JPanel(new BorderLayout());
        chatArea = new JTextArea(); chatArea.setEditable(false);
        JScrollPane chatScroll = new JScrollPane(chatArea);
        chatInput = new JTextField();
        chatInput.addActionListener(e -> sendChat());
        JPanel controls = new JPanel();
        toolBox = new JComboBox<>(new String[]{"FREEHAND","LINE","RECT","OVAL"});
        colorBox = new JComboBox<>(new String[]{"Black","Red","Green","Blue","Magenta"});
        undoBtn = new JButton("Undo"); redoBtn = new JButton("Redo"); clearBtn = new JButton("Clear");
        undoBtn.addActionListener(e -> sendCommand("UNDO"));
        redoBtn.addActionListener(e -> sendCommand("REDO"));
        clearBtn.addActionListener(e -> {
            DrawingAction da = new DrawingAction();
            da.setKind(DrawingAction.Kind.CLEAR);
            sendDraw(da);
            sendCommand("CLEAR");
        });
        controls.add(toolBox); controls.add(colorBox); controls.add(undoBtn); controls.add(redoBtn); controls.add(clearBtn);
        right.add(chatScroll, BorderLayout.CENTER);
        right.add(chatInput, BorderLayout.SOUTH);
        right.add(controls, BorderLayout.NORTH);
        frame.getContentPane().add(canvas, BorderLayout.CENTER);
        frame.getContentPane().add(right, BorderLayout.EAST);
        frame.setVisible(true);
    }

    private void sendChat() {
        String t = chatInput.getText().trim();
        if (t.isEmpty()) return;
        Message m = new Message(Message.Type.CHAT);
        m.setSender(name);
        m.setText(t);
        try { oos.writeObject(m); oos.flush(); } catch(Exception e){}
        chatInput.setText("");
    }

    private void sendDraw(DrawingAction da) {
        Message m = new Message(Message.Type.DRAW);
        m.setSender(name);
        m.setDrawingAction(da);
        try { oos.writeObject(m); oos.flush(); } catch(Exception e){}
    }

    private void sendCommand(String cmd) {
        Message m = new Message(Message.Type.COMMAND);
        m.setSender(name);
        m.setCommand(cmd);
        try { oos.writeObject(m); oos.flush(); } catch(Exception e){}
    }

    private void listen() {
        try {
            while (true) {
                Object obj = ois.readObject();
                if (!(obj instanceof Message)) continue;
                Message m = (Message)obj;
                switch (m.getType()) {
                    case CHAT:
                        appendChat(m.getSender()+": "+m.getText());
                        break;
                    case NOTIFICATION:
                        appendChat("[INFO] " + m.getText());
                        break;
                    case DRAW:
                        DrawingAction da = m.getDrawingAction();
                        if (da.getKind() == DrawingAction.Kind.CLEAR) canvas.clearLocal();
                        else canvas.addRemoteAction(da);
                        break;
                    case CANVAS_SYNC:
                        List<DrawingAction> snap = m.getCanvasSnapshot();
                        canvas.syncCanvas(snap);
                        break;
                    default: break;
                }
            }
        } catch(Exception e){
            appendChat("[ERROR] Connection lost");
        }
    }

    private void appendChat(String t) { SwingUtilities.invokeLater(() -> { chatArea.append(t+"\n"); chatArea.setCaretPosition(chatArea.getDocument().getLength()); }); }

    class DrawingCanvas extends JPanel {
        private java.util.List<DrawingAction> actions = Collections.synchronizedList(new ArrayList<>());
        private DrawingAction current;
        private Point start;
        public DrawingCanvas() {
            setBackground(Color.WHITE);
            MouseAdapter ma = new MouseAdapter() {
                public void mousePressed(MouseEvent e) {
                    start = e.getPoint();
                    current = new DrawingAction();
                    String tool = (String)toolBox.getSelectedItem();
                    current.setColor(parseColor((String)colorBox.getSelectedItem()));
                    current.setStroke(3);
                    if ("FREEHAND".equals(tool)) current.setKind(DrawingAction.Kind.FREEHAND);
                    else if ("LINE".equals(tool)) current.setKind(DrawingAction.Kind.LINE);
                    else if ("RECT".equals(tool)) current.setKind(DrawingAction.Kind.RECT);
                    else if ("OVAL".equals(tool)) current.setKind(DrawingAction.Kind.OVAL);
                    if (current.getKind() == DrawingAction.Kind.FREEHAND) current.addPoint(start.x,start.y);
                }
                public void mouseDragged(MouseEvent e) {
                    if (current == null) return;
                    if (current.getKind() == DrawingAction.Kind.FREEHAND) {
                        current.addPoint(e.getX(), e.getY());
                        addLocalActionPartial(current);
                    } else {
                        repaint();
                    }
                }
                public void mouseReleased(MouseEvent e) {
                    if (current == null) return;
                    if (current.getKind() == DrawingAction.Kind.FREEHAND) {
                        actions.add(current);
                        sendDraw(current);
                    } else {
                        current.setLine(start.x,start.y,e.getX(),e.getY());
                        actions.add(current);
                        sendDraw(current);
                    }
                    current = null;
                    repaint();
                }
            };
            addMouseListener(ma);
            addMouseMotionListener(ma);
        }
        private Color parseColor(String s) {
            switch (s) {
                case "Red": return Color.RED;
                case "Green": return Color.GREEN;
                case "Blue": return Color.BLUE;
                case "Magenta": return Color.MAGENTA;
                default: return Color.BLACK;
            }
        }
        private void addLocalActionPartial(DrawingAction da) {
            repaint();
        }
        public void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            synchronized(actions) {
                for (DrawingAction a : actions) drawAction(g2, a);
            }
            if (current != null && current.getKind() != DrawingAction.Kind.FREEHAND) {
                drawActionPreview(g2, current, start);
            }
        }
        private void drawAction(Graphics2D g2, DrawingAction a) {
            g2.setStroke(new BasicStroke(a.getStroke()));
            g2.setColor(a.getColor());
            if (a.getKind() == DrawingAction.Kind.FREEHAND) {
                List<int[]> pts = a.getPoints();
                for (int i=1;i<pts.size();i++) {
                    int[] p0 = pts.get(i-1); int[] p1 = pts.get(i);
                    g2.drawLine(p0[0],p0[1],p1[0],p1[1]);
                }
            } else if (a.getKind() == DrawingAction.Kind.LINE) {
                g2.drawLine(a.getX1(),a.getY1(),a.getX2(),a.getY2());
            } else if (a.getKind() == DrawingAction.Kind.RECT) {
                int x=Math.min(a.getX1(),a.getX2()), y=Math.min(a.getY1(),a.getY2()), w=Math.abs(a.getX2()-a.getX1()), h=Math.abs(a.getY2()-a.getY1());
                g2.drawRect(x,y,w,h);
            } else if (a.getKind() == DrawingAction.Kind.OVAL) {
                int x=Math.min(a.getX1(),a.getX2()), y=Math.min(a.getY1(),a.getY2()), w=Math.abs(a.getX2()-a.getX1()), h=Math.abs(a.getY2()-a.getY1());
                g2.drawOval(x,y,w,h);
            }
        }
        private void drawActionPreview(Graphics2D g2, DrawingAction a, Point start) {
            g2.setStroke(new BasicStroke(a.getStroke()));
            g2.setColor(a.getColor());
            Point p = getMousePosition();
            int x2 = (p==null)?start.x:p.x, y2=(p==null)?start.y:p.y;
            if (a.getKind() == DrawingAction.Kind.LINE) g2.drawLine(start.x,start.y,x2,y2);
            else if (a.getKind() == DrawingAction.Kind.RECT) {
                int x=Math.min(start.x,x2), y=Math.min(start.y,y2), w=Math.abs(x2-start.x), h=Math.abs(y2-start.y);
                g2.drawRect(x,y,w,h);
            } else if (a.getKind() == DrawingAction.Kind.OVAL) {
                int x=Math.min(start.x,x2), y=Math.min(start.y,y2), w=Math.abs(x2-start.x), h=Math.abs(y2-start.y);
                g2.drawOval(x,y,w,h);
            }
        }
        public void addRemoteAction(DrawingAction da) {
            actions.add(da);
            repaint();
        }
        public void syncCanvas(List<DrawingAction> snap) {
            actions.clear();
            if (snap!=null) actions.addAll(snap);
            repaint();
        }
        public void clearLocal() {
            actions.clear();
            repaint();
        }
    }

    public static void main(String[] args) throws Exception {
        String host = "localhost";
        int port = 9000;
        if (args.length>=1) host = args[0];
        if (args.length>=2) port = Integer.parseInt(args[1]);
        WhiteboardClient c = new WhiteboardClient(host, port);
        c.start();
    }
}
