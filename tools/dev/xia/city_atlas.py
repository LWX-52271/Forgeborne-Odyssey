from pathlib import Path
import sys,json,base64,numpy as np
sys.path.insert(0,"tools/dev")
from xia_render.blueprint import load_blueprint
root=Path("tools/dev/out/xia_capital/pipeline")
p=root/"cityplan1"
def load(stage):
    report=json.loads((root/stage/"report.json").read_text("utf8"))
    assert report['ok'] and report['mode'] in ('release','verify')
    sha=report["jar_sha256"]
    return load_blueprint(str(next((root/"_cache").glob(sha+"*-42/city.bin"))))
def view(b):
    g=b.grid[-255-b.min_x:159-b.min_x,-276-b.min_z:202-b.min_z,-b.min_y:]
    ids=np.array([0 if k in ('minecraft:air','air','') else 1 for k in b.palette],dtype=np.uint8)
    y=g.shape[2]-1-ids[g[:,:,::-1]].argmax(axis=2)
    raw=np.take_along_axis(g,y[:,:,None],axis=2)[:,:,0]
    def kind(k):
        name=k.split(':')[-1]
        for i,group in enumerate([['water'],['leaves'],['grass','fern','dandelion','poppy','cornflower'],['crop','farmland','field_ridge'],['road_soil','gravel','dirt_path'],['thatch','eave','ridge_cap'],['plank','slab','stairs','log','timber','beam','fence','pillar','post','awning'],['wall','plinth','casing'],['rammed_earth','dirt','clay']]):
            if any(v in name for v in group):return i+1
        return 10
    c=np.array([kind(k) for k in b.palette],dtype=np.uint8)[raw]
    return c,y,g
def enc(a):return base64.b64encode(a.T.astype('uint8').tobytes()).decode()
aa=load('lanes1')
bb=load('cityplan1')
a,u,g=view(aa)
b,v,j=view(bb)
both=sorted(set(aa.palette)|set(bb.palette))
def table(d):return np.array([both.index(k) for k in d.palette],dtype=np.int16)
delta=np.any(table(aa)[g]!=table(bb)[j],axis=2)
data=[enc(m) for m in (a,u,b,v,delta)]
page="""<!doctype html><html lang="zh-CN"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>夏都 · 里居与城路</title><style>
*{box-sizing:border-box}body{margin:0;color:#302d21;background:#efeade;font:15px/1.6 system-ui,"Microsoft YaHei",sans-serif}main{max-width:1240px;margin:0 auto;padding:24px;display:grid;grid-template-columns:minmax(280px,1fr) minmax(360px,2fr);gap:24px}h1{font:700 32px serif;margin:10px 0}small{letter-spacing:.12em;color:#74553d}button{cursor:pointer;font:inherit;border:1px solid #b8aa91;padding:7px 10px;background:#fbf8f1;color:inherit;border-radius:4px;margin:3px 3px 3px 0}button.on{background:#374c41;color:white}section a{display:block;color:#7b392a;text-underline-offset:4px;padding-top:7px}ol{padding-left:24px}li{margin-bottom:9px}canvas{width:100%;height:auto;display:block;background:#abae84;cursor:crosshair}figure{margin:0}aside{align-self:start}.key{display:flex;gap:12px;flex-wrap:wrap;margin:15px 0}.key i{width:12px;height:12px;display:inline-block;margin-right:5px}#coords{font:14px monospace;padding:8px 0} @media(max-width:760px){main{display:block;padding:12px}aside{position:static}figure{margin-top:16px}}</style>
<main><aside><small>FORGEBORNE ODYSSEY　/　0.1.19</small><h1>夏都 · 里居与城路</h1>
<p>北向上，每格对应一个方块。点地图可查看附近机位，切换前后对比本阶段施工效果。地图由种子 42 的两份实际蓝图生成，颜色按顶层方块分类。</p>
<div id="controls"><button>翻修前</button><button class="on">翻修后</button><button>改动范围</button></div>
<label><input type="checkbox" checked id="labels">标注街区</label>　<span id="coords">X —　Z —</span>
<div class="key"><span><i style="background:#b78037"></i>茅顶</span><span><i style="background:#77573c"></i>木构</span><span><i style="background:#fcdf99"></i>道路</span><span><i style="background:#488789"></i>水面</span><span><i style="background:#bb4631"></i>变化列</span></div>
<ol><li>西北官署后侧新增收粮、验货两处棚场，车道向西接外环。</li><li>东宅门前横巷通向东路，宅区北侧设候客庭。</li><li>西市南口分设量粮与分装摊位，中央通道接南街。</li><li>十组里居更新，畜栏外增草料场，水边住区北侧增洗晒院。</li><li>田南收粮棚与打谷场隔渠相对，外环沿田外通行。</li></ol>
<div><strong>同机位近景</strong>　<select id="site" style="padding:6px;background:#fffaf0;border:1px solid #b8aa91"></select><br><img alt="同机位近景" id="near" style="width:100%;margin-top:8px;border-radius:4px"></div>
<section><a href="../dwellings1/compare.html">民居近景对照 ↗</a><a href="compare.html">街区与道路对照 ↗</a></section>
</aside><figure><canvas id="map" width="1242" height="1434"></canvas></figure></main>
<script>
const layers=DATA.map(s=>Uint8Array.from(atob(s),c=>c.charCodeAt(0))),can=document.querySelector('canvas'),ctx=can.getContext('2d'),buttons=[...document.querySelectorAll('button')],labels=document.querySelector('#labels');
const palette=['eee7d2','488789','436740','a6b780','819447','fcdf99','b78037','77573c','977151','e4c398','936945'];
let mode=1;
const site=document.querySelector('#site'),near=document.querySelector('#near');
const spots=[['北排长屋','porch',-197,78],['半地穴','pit',-223,79],['匠户','shop',-175,77],['双仓院','court',-218,103],['畜栏农家','farm',-193,98],['临水屋','water',-85,131],['氏族长屋','clan',-215,130],['干栏仓楼','stilt',-182,133],['晒场农舍','side',-120,99],['共井两户','twin',-42,98],['北仓','depots',-190,-185],['西官署','off',-190,-134],['东候客庭','guest',111,-184],['东宅横巷','tree',106,-44],['南市','mart',-190,52],['草料间','cattle',-156,98],['洗晒院','water',-99,75],['收粮棚','rice',78,178],['东园','garden',125,5],['西郊','westroad',-246,63],['外环','cart',85,190]];
spots.forEach(([text],i)=>site.add(new Option(text,i)));
function preview(){
 const i=Number(site.value), d=i<10?'../dwellings1/':'';
 near.src=d+(mode===0?'before/':'after/')+spots[i][1]+'.png';
 near.alt=spots[i][0]+(mode===0?' · 本阶段施工前':' · 本阶段施工后')
}
site.onchange=preview;
can.onclick=e=>{
 const r=can.getBoundingClientRect(),x=(e.clientX-r.left)*414/r.width-255,z=(e.clientY-r.top)*478/r.height-276;
 const ds=spots.map(t=>(x-t[2])**2+(z-t[3])**2);
 site.value=String(ds.indexOf(Math.min(...ds)));preview();
};
function draw(){
preview();
buttons.forEach((b,i)=>b.classList.toggle('on',i===mode));
let index=mode?2:0;
for(let i=0;i<414*478;i++){
let x=i%414,z=i/414|0;
ctx.fillStyle='#'+palette[layers[index][i]];ctx.fillRect(3*x,3*z,3,3);
if(i>=414&&layers[index+1][i]<layers[index+1][i-414]){ctx.fillStyle='#1c221735';ctx.fillRect(3*x,3*z,3,3)}
if(mode===2){ctx.fillStyle=layers[4][i]?'#bb4631':'#fffbef8c';ctx.fillRect(3*x,3*z,3,3)}
}
if(labels.checked){
ctx.textAlign='center';ctx.font='bold 21px sans-serif';
for(let [x,z,t] of [[-187,-236,'墓园'],[-30,-237,'北郊祭场'],[-190,-109,'官署'],[111,-106,'东宅'],[-32,-76,'宫城'],[-190,1,'西市'],[111,35,'东园'],[-199,107,'西里'],[-96,123,'临水里'],[0,112,'百工坊'],[100,130,'东田'],[-185,166,'果园'],...(mode?[[-190,-187,'① 北仓'],[111,-187,'② 候客庭'],[-190,53,'③ 南市'],[-154,98,'④ 草料'],[77,179,'⑤ 收粮']]:[])]){
let w=ctx.measureText(t).width+18,X=(x+255)*3,Y=(z+276)*3;ctx.fillStyle='#293b31e8';ctx.fillRect(X-w/2,Y-18,w,30);ctx.fillStyle='#fff9ec';ctx.fillText(t,X,Y+4)
}}
}
can.onpointermove=e=>{let r=can.getBoundingClientRect();document.querySelector('#coords').textContent='X '+(Math.floor((e.clientX-r.left)*414/r.width)-255)+'　Z '+(Math.floor((e.clientY-r.top)*478/r.height)-276)};
buttons.forEach((b,i)=>b.onclick=()=>{mode=i;draw()});labels.onchange=draw;draw()
</script></html>"""
(p/'atlas.html').write_text(page.replace('DATA',json.dumps(data)),encoding='utf8')
print(delta.sum(),(p/'atlas.html').stat().st_size)