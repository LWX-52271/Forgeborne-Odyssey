import com.lwx.forgeborneodyssey.world.xia.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.File;

class ProtectionCheck {
    public static void main(String[] args) throws Exception {
        BufferedImage map = new BufferedImage(763,763,BufferedImage.TYPE_INT_RGB);
        int core=0, fringe=0;
        for(int x=-381;x<=381;x++) for(int z=-381;z<=381;z++){
            int cx=Math.floorDiv(x+8,16),cz=Math.floorDiv(z+8,16);
            boolean inside=CapitalProtection.intersects(x,z,x,z);
            boolean protectedChunk=CapitalProtection.blocksTree(cx,cz);
            if(inside){
                core++;
                for(int i=-1;i<=1;i++) for(int j=-1;j<=1;j++)
                    if(!CapitalProtection.blocksTree(cx+i,cz+j))throw new AssertionError("canopy");
            }else if(protectedChunk)fringe++;
            if(protectedChunk && (Math.abs(cx)>24 || Math.abs(cz)>24))throw new AssertionError("reference");
            map.setRGB(x+381,z+381,inside?0xb87347:protectedChunk?0xf3cf83:0x497b62);
        }
        if(CapitalProtection.blocksTree(20,0)||!CapitalProtection.blocksTree(6,8)
            ||!CapitalProtection.blocksTree(-21,4)||!CapitalProtection.blocksTree(6,9))throw new AssertionError();
        for (int base : new int[]{-64, 64, 180}) {
            int highestSurface = base + XiaCapitalPlanner.MAX_Y;
            if (CapitalProtection.deepLimit(highestSurface) >= base + XiaCapitalPlanner.MIN_Y)
                throw new AssertionError("geology reaches the blueprint foundation");
        }
        ImageIO.write(map,"PNG",new File(args[0],"protection.png"));
        System.out.println("urban "+core+" margin "+fringe);
    }
}
