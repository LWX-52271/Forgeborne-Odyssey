import com.lwx.forgeborneodyssey.world.xia.CapitalGrid;
import java.util.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
public class CapitalCheck {
    static final int E = CapitalGrid.EDGE, N = 2*E+1;
    static int ground(int x, int z, int seed) {
        return (int)Math.round(25*Math.cos((x+seed)*.018)+15*Math.sin(z*.021)+7*Math.cos((x-z)*.03));
    }
    static int[] generate(int seed, boolean shuffle) {
        int[] heights = new int[N*N];
        Arrays.fill(heights,Integer.MIN_VALUE);
        List<Integer> chunks = new ArrayList<>();
        for(int i=0;i<49*49;i++) chunks.add(i);
        if(shuffle) Collections.shuffle(chunks,new Random(seed));
        for(int chunk:chunks) {
            int cx=chunk/49-24, cz=chunk%49-24;
            for(int sx=-1;sx<=1;sx++) for(int sz=-1;sz<=1;sz++) {
                if(Math.abs(cx-sx*16)>8 || Math.abs(cz-sz*16)>8) continue;
                for(int x=Math.max(cx*16-8,CapitalGrid.min(sx));x<=Math.min(cx*16+7,CapitalGrid.max(sx));x++)
                for(int z=Math.max(cz*16-8,CapitalGrid.min(sz));z<=Math.min(cz*16+7,CapitalGrid.max(sz));z++){
                    int index=(z+E)*N+x+E;
                    if(heights[index]!=Integer.MIN_VALUE) throw new AssertionError("duplicate");
                    int g=ground(x,z,seed);
                    int y=CapitalGrid.grade(x,z,0,g,seed);
                    if(CapitalGrid.distance(x,z)>=CapitalGrid.WIDTH && y!=g) throw new AssertionError("outer seam");
                    if(CapitalGrid.distance(x,z)==0 && y!=0) throw new AssertionError("city");
                    heights[index]=y;
                }
            }
        }
        for(int v:heights) if(v==Integer.MIN_VALUE) throw new AssertionError("gap");
        return heights;
    }
    public static void main(String[] args) throws Exception {
        int edge = CapitalGrid.EDGE;
        for (int region = -3; region <= 3; region++) for (int slot = 0; slot < 10; slot++) {
            int center = region * 80 + slot;
            int[] hits = new int[edge*2+1];
            for (int s=-1;s<=1;s++) {
                int start=center+s*CapitalGrid.STEP;
                if (CapitalGrid.sector(start)!=s) throw new AssertionError(start);
                for (int x=CapitalGrid.min(s);x<=CapitalGrid.max(s);x++) {
                    if (Math.abs(Math.floorDiv(x+8,16)+center-start)>8) throw new AssertionError(x);
                    hits[x+edge]++;
                }
            }
            for (int n:hits) if(n!=1) throw new AssertionError(n);
        }
        for (int h : new int[]{-64,-18,0,14,48,96}) {
            int last = 0;
            for (int i=0;i<=CapitalGrid.WIDTH;i++) {
                int grade=CapitalGrid.grade(285+i,0,0,h,42);
                if (Math.abs(grade-last)>2 || grade < Math.min(0,h) || grade>Math.max(0,h))
                    throw new AssertionError("grade "+grade);
                last=grade;
            }
            if (last!=h) throw new AssertionError("seam");
        }
        System.out.println("Unique coverage across both axes: "+(2*edge+1)+" squared, 70 signed anchors");
        for(int seed:new int[]{42,2026}) {
            int[] heights=generate(seed,false);
            if(!Arrays.equals(heights,generate(seed,true))) throw new AssertionError("order");
            BufferedImage image=new BufferedImage(2*N+8,N,BufferedImage.TYPE_INT_RGB);
            int worst=0;
            for(int z=-E;z<=E;z++) for(int x=-E;x<=E;x++) {
                int i=(z+E)*N+x+E;
                int h=heights[i];
                if(x>-E) worst=Math.max(worst,Math.abs(h-heights[i-1]));
                if(z>-E) worst=Math.max(worst,Math.abs(h-heights[i-N]));
                boolean old=x>=-136 && x<136 && z>=-136 && z<136;
                image.setRGB(x+E,z+E,colour(old ? 0 : ground(x,z,seed),old));
                image.setRGB(x+E+N+8,z+E,colour(h,Math.max(Math.abs(x),Math.abs(z))<=285));
            }
            if(worst>2) throw new AssertionError("synthetic slope "+worst);
            ImageIO.write(image,"png",new File(args[0],"grade-"+seed+".png"));
            System.out.println(seed+" shuffled OK, max synthetic step "+worst+" hash "+Arrays.hashCode(heights));
        }
    }
    static int colour(int h,boolean city) {
        if(city) return 0xe4c894;
        if(h<0) return (74+h)<<16 | (154+h)<<8 | 141-h;
        return (98+3*h)<<16 | (148+h)<<8 | (82+h);
    }
}
