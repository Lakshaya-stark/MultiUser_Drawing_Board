import java.io.Serializable;
import java.util.List;

public class Message implements Serializable {
    public static enum Type { CHAT, DRAW, CANVAS_SYNC, CONNECT, DISCONNECT, COMMAND, NOTIFICATION }
    private Type type;
    private String sender;
    private String text;
    private DrawingAction drawingAction;
    private List<DrawingAction> canvasSnapshot;
    private String command;

    public Message(Type type) { this.type = type; }
    public Type getType() { return type; }
    public void setSender(String s) { sender = s; }
    public String getSender() { return sender; }
    public void setText(String t) { text = t; }
    public String getText() { return text; }
    public void setDrawingAction(DrawingAction da) { drawingAction = da; }
    public DrawingAction getDrawingAction() { return drawingAction; }
    public void setCanvasSnapshot(List<DrawingAction> snap) { canvasSnapshot = snap; }
    public List<DrawingAction> getCanvasSnapshot() { return canvasSnapshot; }
    public void setCommand(String c) { command = c; }
    public String getCommand() { return command; }
}
