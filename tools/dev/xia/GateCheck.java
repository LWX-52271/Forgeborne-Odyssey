import com.lwx.forgeborneodyssey.world.xia.GateLayout;
import java.util.*;
/** Exercises shared game math without bootstrapping Minecraft. */
class GateCheck {
    static void check(boolean ok) { if(!ok)throw new AssertionError(); }
    public static void main(String[] args) {
        int cases=0, split=0;
        for(int base:new int[]{0,3,6}) {
            int r=GateLayout.radius(base),h=GateLayout.height(base);
            for(int x=-16;x<=15;x++) for(int z=-16;z<=15;z++) for(int face=0;face<4;face++) for(int sign:new int[]{1,-1}){
                int dx=new int[]{1,0,-1,0}[face],dz=new int[]{0,1,0,-1}[face];
                Map<String,List<int[]>> chunks=new TreeMap<>();
                for(int col=-r;col<=r;col++)for(int y=0;y<h;y++){
                    int xx=x+col*dx,zz=z+col*dz,slot=GateLayout.slot(base,col,y);
                    check(GateLayout.first(slot)==base && GateLayout.offset(slot)==col && (slot>=11)==(y==2));
                    chunks.computeIfAbsent((xx>>4)+":"+(zz>>4),k->new ArrayList<>()).add(new int[]{xx,zz,slot,y});
                }
                if(chunks.size()>1)split++;
                List<List<int[]>> order=new ArrayList<>(chunks.values());
                if(sign<0)Collections.reverse(order);
                int anchors=0;
                for(var chunk:order)for(var cell:chunk) {
                    int col=GateLayout.offset(cell[2]);
                    check(cell[0]-col*dx==x && cell[1]-col*dz==z);
                    if(col==0 && cell[3]==0)anchors++;
                    if(Math.abs(col)==r)for(int depth=1;depth<=r;depth++){
                        int px=cell[0]+sign*depth*dz,pz=cell[1]-sign*depth*dx;
                        check(Math.abs(px-x)<=r && Math.abs(pz-z)<=r);
                    }
                }
                check(anchors==1);
                cases++;
            }
        }
        for(int t=0;t<=14;t++) {
            float p=GateLayout.progress(0,true,t);
            check(p==GateLayout.progress(p,false,0));
            check(GateLayout.progress(p,false,16)==0);
            check(GateLayout.angle(p)>=0 && GateLayout.angle(p)<=1.571f);
            check(GateLayout.angle(p)<=GateLayout.angle(GateLayout.progress(0,true,t+1)));
        }
        check(GateLayout.progress(0,true,14)==1 && GateLayout.progress(1,false,16)==0);
        System.out.println("gate cases="+cases+" split="+split+" reversals=15");
    }
}
