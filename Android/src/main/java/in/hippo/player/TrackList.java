package in.hippo.player;

import android.graphics.*;
import android.view.*;
import android.widget.ListView;

// Keep normal ListView taps and flings until the system long-press timeout.
final class TrackList extends ListView {
    private final Main owner;
    private final int slop,edge;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds=new RectF();
    private final Path clip=new Path();
    private Bitmap preview;
    private int from=-1,to=-1;
    private float downX,downY,y,offset;
    private boolean consume,moved;
    private long lastFrame;

    TrackList(Main owner){
        super(owner);
        this.owner=owner;
        slop=ViewConfiguration.get(owner).getScaledTouchSlop();
        // The centre of the first/last full row must remain a stationary drop target.
        edge=owner.dp(26);
        setLongClickable(false);
    }

    private final Runnable lift=this::liftRow;
    private void liftRow(){
        if(!owner.opened||!owner.ready||owner.player==null||getCount()<2||!isShown())return;
        int index=pointToPosition((int)downX,(int)downY);
        if(index<0||index!=from)return;
        View row=getChildAt(index-getFirstVisiblePosition());
        if(row==null||row.getWidth()==0||row.getHeight()==0)return;
        long now=android.os.SystemClock.uptimeMillis();
        MotionEvent cancel=MotionEvent.obtain(now,now,MotionEvent.ACTION_CANCEL,downX,downY,0);
        super.dispatchTouchEvent(cancel);
        cancel.recycle();
        consume=true;
        owner.followPlayback=false;
        getParent().requestDisallowInterceptTouchEvent(true);
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        preview=Bitmap.createBitmap(row.getWidth(),row.getHeight(),Bitmap.Config.ARGB_8888);
        row.draw(new Canvas(preview));
        offset=downY-row.getTop();
        y=downY;
        moved=false;
        to=from;
        lastFrame=now;
        invalidate();
        postOnAnimation(scrollEdge);
    }

    private final Runnable scrollEdge=new Runnable(){
        @Override public void run(){
            if(preview==null)return;
            long now=android.os.SystemClock.uptimeMillis();
            float dt=Math.min(32,now-lastFrame);
            lastFrame=now;
            float speed=Math.max(0,y-getHeight()+edge)-Math.max(0,edge-y);
            if(moved&&speed!=0&&y>=0&&y<=getHeight()){
                scrollListBy(Math.round(Math.max(-1,Math.min(1,speed/edge))*owner.dp(890)*dt/1000));
                updateTarget();
            }
            postOnAnimation(this);
        }
    };
    private void updateTarget(){
        if(getChildCount()==0)return;
        float top=getChildAt(0).getTop();
        int row=getFirstVisiblePosition()+Math.round((y-offset-top)/preview.getHeight());
        int next=Math.max(0,Math.min(getCount()-1,row));
        if(next!=to){
            to=next;
            owner.libraryStatus.setText("Move to "+(to+1)+" / "+getCount());
        }
        invalidate();
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e){
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            cancelDrag();
            consume=false;
            downX=e.getX();downY=e.getY();
            from=owner.search.length()==0?pointToPosition((int)downX,(int)downY):-1;
            if(from>=0&&getCount()>1)postDelayed(lift,ViewConfiguration.getLongPressTimeout());
        }else if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN){
            cancelDrag();
        }else if(preview!=null){
            y=e.getY();
            if(Math.abs(y-downY)>slop)moved=true;
            if(moved)updateTarget();
            if(action==MotionEvent.ACTION_UP){
                int src=from,dst=to;
                boolean inside=e.getX()>=0&&e.getX()<=getWidth()&&y>=0&&y<=getHeight();
                cancelDrag();
                if(inside&&src!=dst)owner.moveTrack(src,dst);
            }
            return true;
        }else if(action==MotionEvent.ACTION_UP||Math.hypot(e.getX()-downX,e.getY()-downY)>slop){
            removeCallbacks(lift);
        }
        return consume||super.dispatchTouchEvent(e);
    }

    boolean cancelDrag(){
        removeCallbacks(lift);
        if(preview==null)return false;
        removeCallbacks(scrollEdge);
        preview=null;
        if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);
        owner.libraryStatus.setText("Library · "+getCount());
        invalidate();
        return true;
    }
    @Override protected void onDetachedFromWindow(){cancelDrag();super.onDetachedFromWindow();}

    @Override protected void dispatchDraw(Canvas c){
        super.dispatchDraw(c);
        if(preview==null||getChildCount()==0)return;
        float h=preview.getHeight(),w=getWidth(),r=owner.dp(12);
        float first=getChildAt(0).getTop()-getFirstVisiblePosition()*h;
        float original=first+from*h;
        paint.setColor(0xcb19191d);
        c.drawRect(0,original,w,original+h,paint);
        float top=Math.max(0,Math.min(getHeight()-h,y-offset));
        bounds.set(owner.dp(5),top+2,w-owner.dp(5),top+h-2);
        paint.setColor(0xfa303036);
        c.drawRoundRect(bounds,r,r,paint);
        clip.rewind();clip.addRoundRect(bounds,r,r,Path.Direction.CW);
        c.save();c.clipPath(clip);
        paint.setAlpha(255);
        c.drawBitmap(preview,0,top,paint);
        c.restore();
        paint.setStyle(Paint.Style.STROKE);paint.setColor(owner.accent);paint.setStrokeWidth(owner.dp(1));
        c.drawRoundRect(bounds,r,r,paint);
        paint.setStyle(Paint.Style.FILL);
        if(to!=from){
            float line=Math.max(4,Math.min(getHeight()-4,first+(to+(to>from?1:0))*h));
            c.drawRect(r,line-owner.dp(1),w-r,line+owner.dp(1),paint);
            c.drawCircle(r,line,owner.dp(4),paint);
        }
    }
}
