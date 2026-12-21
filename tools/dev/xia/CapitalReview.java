import com.lwx.forgeborneodyssey.world.xia.CapitalGrid;
import java.nio.file.*;

/** Run with the verified JAR on the classpath. Graphs use synthetic relief only. */
public class CapitalReview {
    static int relief(int x, int seed) {
        return (int)Math.round(25*Math.cos((x+seed)*.018)+7*Math.cos(x*.03));
    }
    static String chart(int seed) {
        StringBuilder out=new StringBuilder("<section><h2>模拟剖面 · "+seed+"　东西向 Z = 0</h2>");
        out.append("<svg viewBox='0 0 842 182'><rect x='136' y='7' width='571' height='141' fill='#f6eed9'/>");
        for(int x:new int[]{-381,-285,-136,136,285,381}){
            out.append("<path stroke='#ccd2c9' d='M"+(421+x)+" 7v143'/><text x='"+(421+x)+"' y='173' text-anchor='middle'>"+x+"</text>");
        }
        String[] colors={"#94a2b2","#c56036","#087869"};
        for(int mode=0;mode<3;mode++){
            out.append("<polyline fill='none' stroke='"+colors[mode]+"' stroke-width='2' points='");
            for(int x=-410;x<=410;x++) {
                int g=relief(x,seed);
                int h=switch(mode) {
                    case 0 -> g;
                    case 1 -> x>=-136 && x<136 ? 0 : g;
                    default -> CapitalGrid.grade(x,0,0,g,seed);
                };
                out.append((421+x)+","+(78-2*h)+" ");
            }
            out.append("'/>");
        }
        return out.append("</svg><details><summary>查看同尺度俯视覆盖图</summary><p>左为旧版，右为本版。米色仅标出蓝图覆盖范围，蓝绿至黄色表示从低到高的模拟地面。</p><img src='grade-"+seed+".png'></details></section>").toString();
    }
    public static void main(String[] args) throws Exception {
        String page="""
            <!doctype html><html lang=zh-CN><meta charset=utf-8><title>夏都自然生成复核</title>
            <style>body{max-width:1000px;margin:3em auto;padding:0 4%;background:#f5f5ef;color:#1b3535;font:16px/1.7 system-ui}section{background:white;padding:1em 2em;margin:20px 0;border-radius:12px}h2{font-size:18px}svg,img{width:100%}text{font:12px system-ui;fill:#455}summary,a{color:#087869;cursor:pointer}</style>
            <small>FORGEBORNE ODYSSEY　/　0.1.19-worldcheck1</small><h1>夏都自然生成复核</h1>
            <p>九个起点共同覆盖 571 × 571 格蓝图，四周最多再延伸 96 格。剖面采用包内坡度算法与合成地形，只展示接缝，省略建筑和蓝图内部起伏。横轴为相对城心的格数，纵向放大两倍。实际地形与水流待实测。</p>
            <b style="color:#94a2b2">━ 模拟原地面</b>　<b style="color:#c56036">━ 旧版截断</b>　<b style="color:#087869">━ 本版过渡</b>　浅色底为完整蓝图范围，重合处由后画的线覆盖。
            """+chart(42)+chart(2026)+"""
            <section><h2>蓝图内的西侧土径</h2><p>近景渲染到蓝图边缘为止，边缘外的底板不参与地形模拟。</p>
            <a href="compare.html"><img src="after/west.png">查看四组同机位对照</a>　<a href="report.json">验包记录</a></section></html>
            """;
        Files.writeString(Path.of(args[0],"review.html"),page);
    }
}
