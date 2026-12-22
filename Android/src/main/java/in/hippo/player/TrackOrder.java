package in.hippo.player;

import java.util.List;

final class TrackOrder {
    interface Move { void apply(int source,int destination); }

    // Move once in the full playlist, then skip over each gap in the filtered view.
    // This preserves hidden slots without replacing or seeking the playing item.
    static void move(List<Integer> slots,int from,int to,Move move){
        if(from==to)return;
        move.apply(slots.get(from),slots.get(to));
        int step=from<to?1:-1;
        for(int i=from;i!=to;i+=step){
            int dst=slots.get(i),src=slots.get(i+step)-step;
            if(src!=dst)move.apply(src,dst);
        }
    }
}
