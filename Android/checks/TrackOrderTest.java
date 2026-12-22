package in.hippo.player;
import java.util.*;
public class TrackOrderTest {
    public static void main(String[] args){
        int tests=0;
        for(int mask=1;mask<1024;mask++){
            List<Integer> slots=new ArrayList<>();
            for(int i=0;i<10;i++)if((mask&(1<<i))!=0)slots.add(i);
            for(int i=0;i<slots.size();i++)for(int j=0;j<slots.size();j++){
                var actual=new ArrayList<>(List.of(0,1,2,3,4,5,6,7,8,9));
                var expected=new ArrayList<>(actual);
                var visible=new ArrayList<>(slots);
                visible.add(j,visible.remove(i));
                for(int k=0;k<slots.size();k++)expected.set(slots.get(k),visible.get(k));
                TrackOrder.move(slots,i,j,(a,b)->actual.add(b,actual.remove(a)));
                if(!actual.equals(expected))throw new AssertionError(actual+" != "+expected);
                tests++;
            }
        }
        System.out.println(tests+" moves passed");
    }
}
