package in.hippo.player;
import android.app.Activity;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import android.text.TextUtils;
import androidx.core.graphics.PathParser;
import static android.view.Gravity.*;

abstract class Ui extends Activity {
    static final int BG=0xff0c0c0e,PANEL=0xff19191d,SOFT=0xff29292f,WHITE=0xfffaf9fa,
        MUTED=0xffacaab5,ORANGE=0xffff6026;
    static final int F=-1,W=-2;
    int accent=ORANGE;
    Typeface body,bold,title;
    void fonts(){
        body=Typeface.createFromAsset(getAssets(),"body.ttf");
        bold=Typeface.create(body,Typeface.BOLD);
        title=Typeface.createFromAsset(getAssets(),"title.ttf");
    }
    int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    GradientDrawable pill(int color,float radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;
    }
    LinearLayout line(boolean vertical){
        LinearLayout v=new LinearLayout(this);v.setOrientation(vertical?1:0);v.setGravity(CENTER);return v;
    }
    <T extends View>T add(LinearLayout row,T v,int w,int h,float weight){
        row.addView(v,new LinearLayout.LayoutParams(w>0?dp(w):w,h>0?dp(h):h,weight));return v;
    }
    <T extends View>T layer(FrameLayout parent,T v,int w,int h,int gravity){
        parent.addView(v,new FrameLayout.LayoutParams(w>0?dp(w):w,h>0?dp(h):h,gravity));return v;
    }
    void gap(LinearLayout row,int n){add(row,new View(this),n,n,0);}
    void flex(LinearLayout row){add(row,new View(this),0,0,1);}
    TextView label(String s,float size,int color){
        TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);
        v.setGravity(CENTER_VERTICAL|START);v.setTypeface(body);v.setSingleLine();
        v.setEllipsize(TextUtils.TruncateAt.END);v.setIncludeFontPadding(false);return v;
    }
    TextView chip(String s,Runnable action){
        TextView b=label(s,13,WHITE);b.setTypeface(bold);b.setGravity(CENTER);
        b.setPadding(dp(12),0,dp(12),0);b.setBackground(pill(SOFT,24));bind(b,action);return b;
    }
    ImageView art(int radius){
        ImageView v=new ImageView(this);v.setBackground(pill(SOFT,radius));v.setClipToOutline(true);
        v.setScaleType(ImageView.ScaleType.CENTER_CROP);return v;
    }
    void bind(View v,Runnable r){
        v.setOnClickListener(x->{
            x.animate().scaleX(.93f).scaleY(.93f).setDuration(65).withEndAction(
                ()->x.animate().scaleX(1).scaleY(1).setDuration(120).start()).start();
            r.run();
        });
    }
    Icon icon(String name,int size,int color,Runnable r){
        Icon i=new Icon(name,size,color);if(r!=null)bind(i,r);return i;
    }
    static final java.util.HashMap<String,Path> ICON_PATHS=new java.util.HashMap<>();
    final class Icon extends View {
        Path path;
        String currentName="";
        int currentColor;
        boolean filled;
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        int size;
        Icon(String name,int size,int color){
            super(Ui.this);this.size=dp(size);this.currentColor=color;
            p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth(1.85f);p.setColor(color);set(name);
        }
        void tint(int c){if(c==currentColor)return;currentColor=c;p.setColor(c);invalidate();}
        void set(String name){
            if(name.equals(currentName)&&path!=null)return;
            currentName=name;
            setContentDescription(name);
            filled=java.util.Arrays.asList("Hippo","Play","Pause","Previous","Next","Liked").contains(name);
            p.setStyle(filled?Paint.Style.FILL:Paint.Style.STROKE);
            Path cached=ICON_PATHS.get(name);
            if(cached==null){
                String data=switch(name){
                    case "Hippo" -> "M6 3H10L9 10H15L16 3H20L17 21H13L14 14H8L7 21H3ZM11 6H14L12 18H9ZM1 9H3L2 15H0ZM21 9H23L22 15H20Z";
                    case "Import" -> "M12 3V16L7 11M12 16L17 11M4 16V20H20V16";
                    case "Equalizer" -> "M5 3V8M5 12V21M3 8H7V12H3ZM12 3V14M10 14H14V18H10ZM12 18V21M19 3V6M17 6H21V10H17ZM19 10V21";
                    case "Search" -> "M10.5 3A7.5 7.5 0 1 0 10.5 18A7.5 7.5 0 1 0 10.5 3M16 16L21 21";
                    case "Back" -> "M15 18L9 12L15 6";
                    case "Album" -> "M12 2A10 10 0 1 0 12 22A10 10 0 1 0 12 2M12 9A3 3 0 1 0 12 15A3 3 0 1 0 12 9";
                    case "Home" -> "M3 10.5L12 3L21 10.5M5 9.5V20H19V9.5";
                    case "Play" -> "M6 4Q6 2 8 3L21 12L8 21Q6 22 6 20Z";
                    case "Pause" -> "M5 4H10V20H5ZM14 4H19V20H14Z";
                    case "Previous" -> "M4 5H7V19H4ZM20 4L8 12L20 20Z";
                    case "Next" -> "M20 5H17V19H20ZM4 4L16 12L4 20Z";
                    case "Shuffle" -> "M3 6H5C11 6 11 18 17 18H21L18 21M21 18L18 15M3 18Q7 18 9 15M15 7L17 6H21L18 3M21 6L18 9";
                    case "Repeat","Repeat one" -> "M4 11V8Q4 5 7 5H19L16 2M19 5L16 8M20 13V16Q20 19 17 19H5L8 22M5 19L8 16";
                    case "Like","Liked" -> "M12 21C-7 10 5 -2 12 6C19 -2 31 10 12 21Z";
                    case "PiP" -> "M10 18H3V5H21V10M13 13H22V20H13Z";
                    case "Expand" -> "M4 10V4H10M14 4H20V10M20 14V20H14M10 20H4V14";
                    case "Close" -> "M6 6L18 18M6 18L18 6";
                    case "Up" -> "M5 15L12 8L19 15";
                    case "Down" -> "M5 9L12 16L19 9";
                    case "List" -> "M3 6H15M3 12H12M3 18H9M19 10V17M19 10L22 11M19 17C19 21 13 21 13 18C13 15 19 14 19 17";
                    default -> "M2 10V14M6 6V18M10 3V21M14 8V16M18 5V19M22 10V14";
                };
                cached=PathParser.createPathFromPathData(data);
                ICON_PATHS.put(name,cached);
            }
            path=cached;invalidate();
        }
        @Override protected void onDraw(Canvas c){
            float s=Math.min(size,Math.min(getWidth(),getHeight()));
            c.translate((getWidth()-s)/2,(getHeight()-s)/2);c.scale(s/24,s/24);c.drawPath(path,p);
        }
    }
}
