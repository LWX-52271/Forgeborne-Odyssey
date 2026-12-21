"""Generate the audience hall's block models and one simple collision box per part."""
from pathlib import Path
import json
from xia.cull_faces import mark, SOLID
root=Path('src/main/resources/assets/forgeborneodyssey')
java=Path('src/main/java/com/lwx/forgeborneodyssey/core/registration/ModBlocks.java')
blocks={}
def box(tex,*coords):
    return tex,coords
# Original, deterministic pixel tiles. Shared village textures stay unchanged.
from PIL import Image
from random import Random
rng=Random(1971)
def tone(rgb,n):
    return tuple(max(0,min(255,c+n)) for c in rgb)
def tile(name,paint):
    im=Image.new('RGB',(16,16))
    im.putdata([paint(x,y) for y in range(16) for x in range(16)])
    im.save(root/'textures/block'/('hall_'+name+'.png'))
def grain(name,base,cross=False):
    lines=[rng.randint(-12,12) for _ in range(16)]
    def paint(x,y):
        if cross: x,y=y,x
        return tone(base,lines[x]+rng.randint(-4,4)+(8 if (x*7+y)%23<3 else 0))
    tile(name,paint)
grain('cedar',(121,76,45))
grain('heartwood',(137,91,54),True)
grain('honey',(158,111,66))
grain('lacquer',(53,28,23),True)
grain('cinnabar',(145,44,27),True)
def tamp(x,y):
    offsets=[13,5,1,-5,-8,-3,3,6,1,-6,-4,1,5,-2,-6,-12]
    return tone((162,132,90),offsets[y]+rng.randint(-6,6))
def plinth(x,y):
    if y<9: return tamp(x,y)
    if y==9: return (100,78,53)
    j=(x+(5 if y>12 else 0))%16
    if y==12 or j in (0,10): return (109,94,74)
    return tone((146,132,108),rng.randint(-8,8)+(13 if y in (10,13) else 0))
tile('plinth',plinth)
tile('coping',lambda x,y: tone((130,95,58),rng.randrange(9)) if y in (2,3,14) else tamp(x,y))
def inlay(x,y):
    u,v=abs(2*x-15),abs(2*y-15)
    d=u+v
    if d>16: return (97,32,21) if d in (20,22) else (53,28,23)
    if d==16: return (217,162,85)
    if d<=4: return (39,32,25)
    if d in (8,10): return tone((91,153,134),rng.randrange(16))
    return (158,51,30)
tile('disc',inlay)
def band(x,y):
    d=abs(2*y-15)
    if d==7: return (195,135,71)
    if d>7 or d==3: return (55,28,22)
    return tone((131,38,26),rng.randrange(8))
tile('border',band)
# A pair of outspread wings on a black lacquer field. Mirror around the shaft.
wing = [
    "........", ".......g", "r.....gg", "rr.....r",
    ".grr..rr", "..grrrrr", "r...grrg", ".rrr.grj",
    "..grrrrg", "....grrg", "...rr.gr", "..g..grr",
    "....gr.r", "...g..rg", ".....r..", "........",
]
inks={'.':(53,28,23),'r':(172,55,30),'g':(218,162,85),'j':(112,168,144)}
tile('wings',lambda x,y: inks[wing[y][min(x,15-x)]])
wood='hall_cedar'
red='hall_cinnabar'
black='lacquer_tray_black'
rope='ridge_rope'
gold='ridge_rope'
stone='polished_limestone_block'
mat='straw_mat'
def part(name,zh,en,*pieces):
    blocks['hall_'+name]=(zh,en,pieces)
part('foot','殿柱石础','Hall column base',box(stone,0,0,0,16,5,16),box(stone,1,5,1,15,9,15),box(wood,2,9,2,14,16,14))
part('post','殿柱','Hall post',box(wood,2,0,2,14,16,14))
part('capital','束绳柱头','Bound post head',box(wood,2,0,2,14,8,14),box(rope,1,4,1,15,7,15),box(wood,1,8,1,15,12,15),box(wood,0,12,0,16,16,16))
part('beam','殿梁','Hall beam',box('hall_heartwood',0,0,0,16,16,16))
part('lintel','朱边门楣','Lacquer lintel',box(wood,0,0,0,16,16,16),box(red,0,3,-0.25,16,6,0),box(gold,6,2,-0.5,10,7,-0.25))
part('panel','朱黑漆屏','Lacquer screen',box('hall_lacquer',0,0,6,16,16,10))
part('wings','展翼纹漆屏','Wing inlay',box('hall_wings',0,0,6,16,16,10))
part('border','朱纹屏边','Screen border',box('hall_border',0,0,6,16,16,10))
part('plinth','护脚夯土','Stone-footed earth',box('hall_plinth',0,0,0,16,16,16))
part('coping','夯土压顶','Earthen coping',box('hall_coping',0,0,0,16,16,16))
part('seat','编织礼席','Woven court mat',box(wood,0,0,0,16,1,16),box(mat,1,1,1,15,2,15))
part('royal_mat','漆边王席','Lacquer bordered mat',box(red,0,0,0,16,2,16),box(mat,1,2,1,15,3,15))
part('table','朱缘低案','Low lacquer table',box(black,1,0,3,3,7,13),box(black,13,0,3,15,7,13),box(red,0,7,1,16,8,15),box(black,0,8,1,16,9,15),box(red,3,9,5,13,10,11),box(gold,5,10,6,11,11,10))
part('thatch','殿顶茅束','Hall thatch course',box('thatch',0,0,0,16,8,16))
part('eave','露椽茅檐','Exposed rafters',box('thatch',0,4,0,16,16,16),box('hall_honey',2,0,0,6,4,16),box('hall_honey',10,0,0,14,4,16),box(rope,0,8,-0.5,16,10,0))
part('light','高窗直棂','Clerestory',box('hall_honey',3,0,7,5,16,9),box('hall_honey',11,0,7,13,16,9),box('hall_honey',0,7,6,16,9,7))
part('seal','玉色菱纹屏心','Lozenge inlay',box('hall_disc',0,0,6,16,16,10))
part('door_leaf','朱边板扉','Bound plank leaf',box(wood,0,0,6,16,16,10),box(red,0,0,5,16,2,6),box(rope,6,0,4,10,3,5))
def emit(path,obj):
    path.write_text(json.dumps(obj,ensure_ascii=False,indent=2)+'\n','utf8')
# Visual trim, table legs and lattice slats never add collision sub-shapes.
full=(0,0,0,16,16,16)
bounds={
    'foot':full, 'post':(2,0,2,14,16,14), 'capital':full, 'beam':full,
    'seat':(0,0,0,16,2,16), 'royal_mat':(0,0,0,16,3,16),
    'table':(0,0,1,16,9,15), 'light':(0,0,6,16,16,9),
    'thatch':(0,0,0,16,8,16), 'eave':full, 'lintel':full,
    'plinth':full, 'coping':full,
    **{k:(0,0,6,16,16,10) for k in ('panel','border','seal','wings','door_leaf')}
}
reg=[]
for name,(zh,en,parts) in blocks.items():
    elements=[]
    for tex,c in parts:
        elements.append({'from':c[:3],'to':c[3:],'faces':{d:{'texture':'#'+tex} for d in ('up','down','north','east','south','west')}})
        if name in ('hall_plinth','hall_coping'):
            for d in ('up','down'):
                elements[-1]['faces'][d]={'texture':'#rammed_earth'}
    textures={t:'forgeborneodyssey:block/'+t for t,_ in parts}
    if name in ('hall_plinth','hall_coping'):
        textures['rammed_earth']='forgeborneodyssey:block/rammed_earth'
    textures['particle']=textures[parts[0][0]]
    model=dict(textures=textures,elements=elements)
    mark(model)
    emit(root/'models/block'/f'{name}.json',model)
    emit(root/'blockstates'/f'{name}.json',{'variants':{'facing='+d:{'model':'forgeborneodyssey:block/'+name,'y':i*90} for i,d in enumerate(('north','east','south','west'))}})
    shape='Block.box('+', '.join(map(str,bounds[name[5:]]))+')'
    material='MapColor.DIRT, SoundType.GRAVEL' if name in ('hall_plinth','hall_coping') else 'MapColor.WOOD, SoundType.WOOD'
    factory = f'DirectionalShapeBlock.solidCube({shape}, {material})' if name in SOLID else f'new DirectionalShapeBlock({shape}, {material}, false)'
    reg.append(f'    public static final RegistryObject<Block> {name.upper()} = BLOCKS.register("{name}",\n            () -> {factory});')
for i,lang in enumerate(['zh_cn','en_us']):
    p=root/'lang'/f'{lang}.json'
    s=p.read_text('utf8')
    entries={f'block.forgeborneodyssey.{k}':v[i] for k,v in blocks.items()}
    entries={k:v for k,v in entries.items() if '"'+k+'"' not in s}
    if entries:
        p.write_text(s.replace('{',json.dumps(entries,ensure_ascii=False,indent=2)[:-2]+',',1),'utf8')
s=java.read_text('utf8')
start='    // BEGIN hall parts'
end='    // END hall parts'
if start not in s:
    i=s.index('    public static final RegistryObject<Block> THATCH_EAVE')
    i=s.rfind('\n    public static final RegistryObject<Block>',0,i)
    # Place before the next declaration, outside preceding comments.
    i=s.index(';',i)+1
    s=s[:i]+'\n'+start+'\n'+end+s[i:]
java.write_text(s[:s.index(start)]+start+'\n'+'\n'.join(reg)+'\n'+s[s.index(end):],'utf8')

