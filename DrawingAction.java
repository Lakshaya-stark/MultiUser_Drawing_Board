import java.awt.BasicStroke;
import java.awt.Color;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class DrawingAction implements Serializable {
    public static enum Kind { FREEHAND, LINE, RECT, OVAL, CLEAR }
    private Kind kind;
    private List<int[]> points;
    private int x1,y1,x2,y2;
    private int stroke;
    private int rgb;
    public DrawingAction() { points = new ArrayList<>(); stroke = 2; rgb = Color.BLACK.getRGB(); }
    public void setKind(Kind k) { kind = k; }
    public Kind getKind() { return kind; }
    public void addPoint(int x,int y){ points.add(new int[]{x,y}); }
    public List<int[]> getPoints(){ return points; }
    public void setLine(int a,int b,int c,int d){ x1=a;y1=b;x2=c;y2=d; }
    public int getX1(){return x1;} public int getY1(){return y1;} public int getX2(){return x2;} public int getY2(){return y2;}
    public void setStroke(int s){ stroke = s; } public int getStroke(){ return stroke; }
    public void setColor(Color c){ rgb = c.getRGB(); } public Color getColor(){ return new Color(rgb); }
}
