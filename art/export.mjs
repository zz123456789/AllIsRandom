// Pixel sources for All Is Random. Each glyph is exactly one texel.
// Node 22+, no dependencies. Run "node art/export.mjs --install" to sync all targets.
import { deflateSync, crc32 } from 'node:zlib'
import { mkdirSync, writeFileSync, readdirSync, existsSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
const root=resolve(dirname(fileURLToPath(import.meta.url)), '..')
const palette={
  '.':'00000000', '#':'221b30', 1:'332b43',2:'494057',3:'655f77',4:'89899d',
  5:'acb4c3',6:'d4e2e5',7:'f8fffb',
  // leather, brass, ivory
  a:'492630',s:'71382e',d:'9b5132',f:'c97b40',h:'f4ad54',j:'ffdb75',k:'ffface',
  // gemstone faces and shadows
  R:'ff575d',r:'b1274f',O:'ff9439',o:'d45c28',Y:'ffe458',y:'d09d19',
  L:'a1ed4a',l:'599f36',G:'26d88a',g:'158461',T:'4eece3',t:'179ea9',
  B:'4295fe',b:'264ac0',V:'a678fa',v:'6336af',P:'ff74cb',p:'ac3698',
  // sea glass, mahogany, leaves
  A:'183e58',S:'2c617c',D:'5897af',F:'92d6dd',H:'c8ffef',M:'ffb9cc',
  q:'283a26',w:'385f28',e:'6eae35',i:'c5f577',
  z:'582339',x:'922438',c:'ce3437',n:'f47766',m:'ffbea0',
  u:'59362e',U:'774535',I:'985e46',K:'bc8059',J:'e1a475',
  X:'5e2580',Z:'3c205f'
}
function grid(w=16,h=16,bg='.') {return Array.from({length:h},()=>Array(w).fill(bg))}
function stamp(out,x,y,source){
  const rows=typeof source==='string'?source.trim().split(/\s+/):source
  rows.forEach((row,j)=>[...row].forEach((ch,i)=>{
    if(!palette[ch] || !out[y+j] || out[y+j][x+i]===undefined) throw Error([row,x+i,y+j,ch])
    if(ch!=='.') out[y+j][x+i]=ch
  }))
  return out
}
const sprites=new Map()
function icon(name,data){
  const rows=data.trim().split(/\s+/)
  const w=Math.max(...rows.map(r=>r.length))
  if(w>16||rows.length>16) throw Error(name+' '+w+'x'+rows.length)
  sprites.set(name,stamp(grid(),Math.floor((16-w)/2),Math.floor((16-rows.length)/2),rows))
}
// The block is an opaque, bevelled prism with four sunken corner studs.
// A two-texel stroke and a full shadow keep the question mark legible at a distance.
icon('block',`
rrrrooooyyyyllgg
rMMnhhjjkkjiLLGg
rMrrhoOOYYyLlggg
rnrRR#######lGGt
rRRR##77777##GTt
rRrr#77###77#TTt
rRro#76#t#76#Ttt
rRoo####t#76#tBb
rOrRrt##76##tBBb
pRrrt#776##tBBbb
pPPpt#66##BBbVBb
pPPrt####tBbvVVv
pPppv#77#tBvVvvv
pPppv#66#bvvVvvv
pPPPP######VVVvv
ppppppvvvvvvvvvZ
`)
icon('giver',`
......zz
....zzmRz.aa
...zMMRRzaYOa
...zPRRr#YkOa
.##vp#jjj#yya
#VPVvjkYjLGwq
#Vvb#jyylLiLq
.##bBT#GGLlwq
...#BBTTgqqq
....##tgg#..qw
.qw...qwq.qweq
.qieqqweqqieq
..qweqewweeq
...qqweweqq
.....qwqq
......q
`)
icon('wand',`
......#####
....##77kkh##
...#76jjhfhjh#
..#7kjfffdfYOh#
.#7jdfjkkjdfRO#
.#6ffk7766hfrd#
#7jfkkPdT5kjdp#
#6dfjVb#GB6fdv#
#5hdf5vBt6hdb#
#4jfdh66jhdt#
.#d6fdfddftg#
..#d76fhjGg#
...#45jLll#
....######
`)
icon('spawn_egg',`
.....####
....#6676#
...#7RR766#
..#7mRr6OO5#
..#76666Oo5#
.#7YYY765554#
.#6YYy55LL54#
#677765LlL543#
#65GG654445Tt#
#55Gg544TTtt3#
#54g4444Tt432#
.#44BB4433V2#
.#33Bb33Vvv2#
..#3222v222#
...########
`)
icon('potion',`
.....aaaa
.....ahfd
....AaaaaA
....F77FDs
....ASFFD3
.....A76A
....A77HDA
...A76..6DA
..A77...6FDA
.A7HROYYLGtSA
.A77oYYLLGtSA
.AFOLLGGTTbSA
.ADTGGTTBBvSA
..ASBBBbVvpA
...ADVVvp3A
....AAAAAA
`)
icon('sword',`
.............###
............#7R#
...........#7Ro#
..........#7Oo#
.........#7Yy#
........#kLl#
.......#iGg#
..##..#HTt#
..#j##FTb#
..#hj#Bv#
...#jT#v#
...#d#jh#
..#fs##fj#
.#hs#..###
#jda#
### 
`)
icon('pickaxe',`
.....#####
....#7kkjh##..##
.....#RROOYy##f#
......###oYLF#s#
.........##iL##
.........#d#GG#
........#fs##Tt#
.......#hs#.#Tt#
......#fd#..#FB#
.....#fs#....#B#
....#hs#.....#V#
...#fd#......#v#
..#fs#........#
.#hs#
#hd#
###
`)
icon('fruit',`
........a..qqq
.......adqqiLq
.......afqLeq
...zzz.adqwq
..zmnnzazzRRzz
.zm7nRnRRRROOoz
.z7mRRRRROOYYoz
zmnnRRcOOYYLLlz
znRRccOOYYLGGgz
zRRrcxyYLLGGtgz
zRrcxxlLGTTTtbz
.zrcxxgGTTBBbz
.zxrxxttBBbvvz
..zzxzbBbvvvz
...zz.zzvvvz
.......zzzz
`)
icon('watch',`
......aaaa
.....ah..ha
......ahha
....aajkkjaa
...ajh####hfa
..aj#12Y221#fa
.ah#1OR722G1#da
.aj#1r172gG1#fa
.aj#R2172T2t#ha
.ah#p22k772T#fa
.af#1P112Bb1#da
..af#1Vvbb1#da
...adf####fda
....aadffdaa
......aaaa
`)
icon('music',`
.....######
...##233112##
..#1443211223#
.#144311223343#
.#44312rrO2332#
#2331rROYyL1221#
#2312pO##LLg111#
#111pPR##GGT211#
#112pVVBBTTt213#
#1222vvBBtb1332#
.#23211bb12342#
.#123321123331#
..#1221112211#
...##111111##
.....######
`)
icon('box',`
.############
#677666555554#
#6RROYYLLGGT4#
#5RroYYlLGgt3#
#2rr########2#
#1##1jkjj1##1#
#344#7k7j#343#
#243#h#jd#332#
#122#ffdsa221#
#3Ps######Bb2#
#3PPpVvVBbBb2#
#2pppvvVbbb12#
#543333332222#
.############
`)
icon('firework',`
..........zzzzz
.........znRRrz
........zmRRcrz
........zRrcxxz
........zcxxzz
.......#7zxxz
......#7mkzz
.....#7RO6#
....#7OYy#
...#7LLg#
...#GGT#
..##TBb#
.#d#Bv#
#h#zv#
#a.z#
`)
// Plate set uses cold iron, charcoal underlayers, and a narrow spectrum inlay.
icon('helmet',`
...########
..#67766655#
.#6755555443#
#765544434433#
#654443223432#
#5ROYLLGGTBVv#
#4royl#j#tbv2#
#53###1#1##32#
#54#111111#32#
#43#1....1#32#
#32#......#21#
.##........##
`)
icon('chestplate',`
.####......####
#7665#....#6554#
#65544####54443#
#5RROy5445LGGTt#
#4rrro#55#ggttb#
#432#5Y##G4#2bV#
.###456jG43#### 
...#655#5432#
...#54444332#
...#43322332#
...#54443332#
...#43##h#32#
...#225jj421#
...#331##132#
....########
`)
icon('leggings',`
.##########
#7655555443#
#43RR#jj#Bv#
#2roo#ff#bv#
#65444##432#
#5443223332#
#5432##3432#
#432#..#432#
#6YY#..#TGg#
#5LL#..#BbV#
#4lg#..#bvv#
#543#..#432#
#432#..#321#
#322#..#211#
.###....###
`)
icon('boots',`
.#####..#####
.#765#..#654#
.#5RO#..#5TG#
.#4YY#..#4TB#
.#3Ll#..#3bv#
.#443#..#432#
#6543#..#4433#
#7654#..#65543#
#5443#..#54432#
#3222#..#32221#
.####....#####
`)

icon('arrow',`
............####
...........#777#
..........#6FT4#
...........#B54#
..........#h#S#
.........#h#.# 
........#h#
.......#h#
......#h#
..##.#h#
.#R##h#
.#OYh####
.#GhLGg#
.#h#TT#
.hs###
.a
`)
// Bent wood and a taut string. Minecraft's item/bow transform expects the
// arrow to point toward the top left. Keep the grip fixed as the tips flex.
for(let frame=0;frame<4;frame++){
  const bow=grid()
  const line=(x,y,X,Y,c)=>{
    const n=Math.max(Math.abs(X-x),Math.abs(Y-y))
    for(let i=0;i<=n;i++) bow[Math.round(y+(Y-y)*i/n)][Math.round(x+(X-x)*i/n)]=c
  }
  const tip=[2,2,2,3][frame], draw=8+frame
  line(tip,14,draw,draw,'5')
  line(14,tip,draw,draw,'5')
  const arm=[[14,tip],[13,tip],[12,tip],[11,tip],[10,2],[9,2],[8,3],[7,3],[6,4],[5,5]]
  const arc=arm.concat(arm.slice(0,-1).reverse().map(([x,y])=>[y,x]))
  const colors='jfdROYLaftfaGTBVdfj'
  arc.forEach(([x,y],i)=>{
    for(const [dx,dy] of [[0,-1],[-1,0],[0,1],[1,0]])bow[y+dy][x+dx]='#'
    if(i>0 && i<arc.length-1) bow[y+1][x+1]='#'
  })
  arc.forEach(([x,y],i)=>{
    bow[y][x]=colors[i]
    if(i>0 && i<arc.length-1) bow[y+(x>=y?1:0)][x+(x<y?1:0)]=i<9?'a':'1'
  })
  if(frame){
    for(let x=frame+1;x<=draw;x++){bow[x][x]='h';bow[x][x+1]='a'}
    stamp(bow,frame,frame-1,'7..\nFT.\n.SD')
    stamp(bow,draw-1,draw-1,'O..\n.YG\n.T.')
  }
  sprites.set(frame?'bow_pulling_'+(frame-1):'bow',bow)
}
icon('villager',`
..##########
.#JJJKKKKIIU#
.#KKKKKIIIIU#
.#mROYLLGTBV#
.#rroylggtbv#
.#KIIIIIIIII#
.#IuuuuuuuuU#
.#K7gIKKIg6U#
.#IJGIJIGLGU#
.#IKuIJIUUKU#
.#UIuIKIUUIu#
..#UuIUuUuu#
.#ROaUUauGBb#
.#droaajgBt2#
..###ffh####
.....###
`)
icon('name',`
...........####
..........#6jk5#
.........#76##4#
........#7j4##3#
.......#7jjd44f#
......#7jhjjhf#
.....#7jhrrhf#
....#7jhRrof#
...#7jhYYhf#
..#7jLLghf#
.#7jGTtff#
#7jTBbhf#
#hBbvff#
.#vphf#
..#fd#
...##
`)
icon('texture',`
......#####
....##7kkjj##
...#7jhRRROOj#
..#7jrrrYoYYhf#
.#7jhfffhYYLlh#
.#kjhffddLGGgd#
#7jpPffddgggfds#
#khPPpfdsdddhsd#
#jhVvffds##dhsd#
#hfVvBfd#..#hss#
#hfBbbfd#..#ds#
.ajhTTGfd##ds#
.ahhTtgfhdds#
..adfffhdds#
....assssa
`)
icon('wormhole',`
.........zzz
....ppprrRRrz
..ppPPRRmRRroz
.vpPprrrooOhOo
.vVvz###zooYYyo
vVPz#11##zYkYyl
vVv#1###1#ylLlq
bVZ##1Vv#1#lLiq
bBZ#1#pv#1#gGLq
bBb#1#1##1#GTg
.bBbz#11##gtHg
.bFBb####gTTtA
..bbBTttTTTtA
...AbBFFTBtA
.....AbbAA
`)
icon('back_accessory',`
###..........###
#76##......##76#
#6T76#....#76R5#
#5BT76#..#76OR4#
#4bBT76##76YOo3#
.#3bBT5jj5YOo2#
.#V3bF6jf6Yo2R#
.#vV35#hh#3oRr#
.#2vV4#dd#ORr2#
..#2vP#..#Rr2#
..#3pP#..#rr3#
..#2p#....#r2#
...#2#....#2#
....#......#
`)
icon('belt',`
..aaaaaaaaaa
.aIfffhhhhffa
aIdssaaaaaUdda
afuua....auusa
ahaa......aaIa
akhaaa..aaafda
ahRROyaaaTBVpa
adrr##jj##bbva
asss#kddh#dssa
.aaa#jjhf#aaa
....aahhaa
`)
icon('ring',`
.....#####
....#7mYLT#
...#mROYLGB#
...#rrogtbv#
..aahvVbbvhaa
.ajhah###hdhda
ajhaaajjjdaahda
aksa..aaa..asfa
aja.........ada
aja.........afa
ahsa.......ahda
.aha.......ada
.afha.....ahda
..afhaaaaahda
...adfhhhdda
.....aaaaa
`)
icon('head_accessory',`
.......aa
......ahha
.aa...ajfa...aa
aka..ajYYha..aka
aja.aajOOhaa.aja
ahaahajRrhahhaha
afjRfa#77#afBTfa
ahroa#7TTB#abvda
afjah#TBBv#hajda
adjhhh#bv#hjjhda
.adaaaj##jaadda
...aaahhhhaaa
......aaaa
`)
icon('hand_accessory',`
....aaaaaa
..aajkjhffaa
.ahjhaaaadhfa
akhda....asdha
ajda......asfa
afhha......aha
adjjhaa....afa
ahROYhhaaaakja
ajroYLGjhhhjha
afhyylGTBVPpfa
.adhjlgTbvvha
..asfjhhhjhda
....asdffdaa
......aaaa
`)
icon('foot_accessory',`
.............##
...........##7#
.......####76T#
.......#7H6TTt#
.....aa#FTTb###
....ajh#5BbV6#
...ahYO#4vV##
...ahRr#3vV5#
...afra#2v##
...afha###
.aaafkja
ajhhhjfha
akjffhdda
ahfdsssa
.aaaaaa
`)
icon('necklace',`
.aaa......aaa
ajhda....ajfda
aha.aa..aa.afa
aja..haah..aha
aha..affa..afa
.aja..aa..aha
.aha......afa
..aja.aa.aha
...ahaYhaha
....ajYjfa
...a7RROhfa
...ajOYLlha
...afLGGTda
....afTBda
.....avva
......aa
`)
icon('charm',`
......aaaa
.....aj..ha
.....af..da
...aaahjjhaaa
.aajkkjhhjjjhaa
ahj#rROYLGTB#hfa
aj#2roylgtbv2#ha
ah#32##j##122#fa
af#32#7kk#112#da
.ad#2##h##12#da
.ad#32#j#112#da
..ad#32#112#da
...af#3221#da
....af####da
.....afhhda
.......aa
`)
// UVs are in texels, with transparent gaps for the face, hands and core
// skin. Only draw the boxes rendered by each equipment slot.
const armor=grid(64,32), legs=grid(64,32), baby=grid(64,64)
function rect(a,x,y,w,h,c){for(let j=y;j<y+h;j++) a[j].fill(c,x,x+w)}
function band(a,x,y,width,pattern){for(let k=0;k<width;k++) a[y][x+k]=pattern[k%pattern.length]}
function metal(a,x,y,w,h){
  for(let j=0;j<h;j++)band(a,x,y+j,w,j===0?'5654':j===h-1?'2112':j%5===1?'4543':'3432')
}
metal(armor,8,0,8,8)
stamp(armor,8,0,`
45565554
45655443
45544443
44443333
34333323
43432332
34433223
33332222`)
metal(armor,0,8,32,7)
band(armor,0,10,32,'VTGLLYORROYLLGTBVPPVBTGLLOYRRpvV')
band(armor,0,11,32,'btgllyorroylggtbvppvbtglloyrrppv')
stamp(armor,8,8,`
56655554
55455443
ROYjjGTB
ro#77#tb
41.55.13
32....12
23....21`)
// Clear helmet around eyes. The dark crown behind the head is separate.
for(let y=12;y<15;y++)rect(armor,9,y,6,1,'.')
stamp(armor,8,12,'42.54.23\n32....12\n23....21')
rect(armor,7,14,1,1,'.');rect(armor,16,14,1,1,'.')
stamp(armor,24,10,'ROYLLGTB\nroyllgtb\n22344322\n12233221\n11122111')
// Chest, shoulder blades and the two mirrored sleeves.
metal(armor,20,16,8,4);rect(armor,28,16,8,4,'2')
metal(armor,16,20,24,12)
stamp(armor,20,20,`
65....54
655..544
5RO44GT4
4roYYgt3
43#jj#32
543##433
35444332
23333221
54433443
33222223
221hh122
112dd211`)
rect(armor,22,20,4,1,'.');rect(armor,23,21,2,1,'.')
stamp(armor,32,20,`
55555554
4ROYLGt4
3r###gb3
2#777#22
2#6#7#22
23#76#32
33#6#333
432#2343
43#7#343
322#2223
211dd112
11122111`)
metal(armor,44,16,4,4)
metal(armor,40,20,16,6)
band(armor,40,22,16,'ROYLLGTBVPVTGLOY')
band(armor,40,23,16,'royllgtbvpvTgloy')
stamp(armor,44,20,'6765\n5544\nYLTB\nygtb\n3222\n2111')
metal(armor,40,28,16,3)
band(armor,40,29,16,'tglyortbbtglyort')
// Feet and soles. Do not paint the knee section on the outer layer.
rect(armor,8,16,4,4,'1')
metal(armor,0,26,16,6)
band(armor,0,27,16,'ROYLLGTBVPVTGLOY')
band(armor,0,28,16,'royllgtbvpvtgloy')
stamp(armor,4,29,'6554\n5443\n2111')
metal(legs,16,29,24,3)
band(legs,16,30,24,'rorROYLLGTBbvpppVVVTGTBb')
metal(legs,4,16,4,4);metal(legs,0,20,16,11)
stamp(legs,4,20,'3443\n4332\n3432\n2332\n5443\n65T4\n54B3\n32b2\n2221')
stamp(legs,0,20,'3333\n3Rr3\n3Oo3\n3Yy3\n3Ll3\n3Gg3\n3Tt3\n3Bb3\n3Vv3')
// 26.1 has a separate UV layout for baby humanoid equipment.
metal(baby,8,0,9,8)
metal(baby,0,8,34,6)
band(baby,0,9,34,'VTGLLYORROYLLGTBVPPVBTGLLYOR')
band(baby,0,10,34,'vtgllyorroylggtbvppvbtgllyor')
rect(baby,9,11,7,3,'.');rect(baby,6,14,13,1,'.')
stamp(baby,11,11,'4j3\n2h2')
metal(baby,0,20,18,5);metal(baby,21,20,19,3)
band(baby,0,21,18,'ROYLGTVVPBGTLYOR')
band(baby,21,21,19,'ROYLGTVVPBGTLYOR')
metal(baby,33,17,2,3);metal(baby,33,25,2,3)
metal(baby,3,25,6,7);metal(baby,18,27,12,3)
metal(baby,30,28,10,3)
band(baby,3,28,6,'RYLGTB');band(baby,18,28,22,'ROYLGTVVPBGTLYOR')
rect(baby,0,32,12,1,'2');rect(baby,0,39,18,2,'2')
// Villager mesh: head, projecting nose, robe, crossed arms and boots.
const skin=grid(64,64)
rect(skin,8,0,16,8,'I')
rect(skin,0,8,32,10,'I')
band(skin,0,8,32,'KJKKIKKI')
band(skin,0,9,32,'IKIKI')
band(skin,0,10,32,'ROYLLGTBVPVTGLYO')
band(skin,0,11,32,'royllgtbvpvtglyo')
band(skin,0,16,32,'IIUI')
band(skin,0,17,32,'UUuU')
stamp(skin,8,8,`
JKKKKKKI
KJKKKIKI
ROYLLGTB
royllgtb
KuuuuuuI
K7gIIg7U
IKUIIUKI
IIKIIIII
UIUuuUIU
UUIIIUUu`)
rect(skin,26,0,4,2,'I')
rect(skin,24,2,8,4,'U')
stamp(skin,26,2,'IK\nJK\nKI\nUu')
// Fabric band is raised a half texel above the forehead.
band(skin,32,10,32,'VTGLLYORROYLLGTBVPPVBTGLLYORRRvv')
band(skin,32,11,32,'vtgllyorroylggtbvppvbtgllyorrrvv')
rect(skin,4,22,8,4,'2');rect(skin,0,26,16,12,'2')
band(skin,0,35,16,'sddU');band(skin,0,36,16,'sUuU');band(skin,0,37,16,'uuua')
rect(skin,22,20,16,6,'A');rect(skin,16,26,28,12,'S')
rect(skin,6,38,16,6,'S')
for(let y=44;y<64;y++)band(skin,0,y,28,'ASASSSSASAASSSASSAAASSAAASSS')
band(skin,0,44,28,'SSSD');band(skin,0,45,28,'DSDD')
stamp(skin,6,44,`
hKIKIIKh
oJIIIUfy
SdjuujdS
ASfhjfSA
ASSddSSA
DAShjSAD
SAAjjAAS
ASAOfSAS
SSAhfASS
SAAjfASS
SAAdfAAS
Sdshhfss
saajhaaa
AASfhSSA
ASSfhSAS
SASdhASA
SSSdhSSS
ASAdhSAS`)
stamp(skin,20,45,'ShhhhhSA\nhAAAAAhS\nhAkkkAhA\nhAkAkAhA\nhAAkkAhA\nhAAkAAhA\nhAAAAAhA\nhAAkAAhA\nShhhhhSA')
band(skin,0,55,28,'dfdss');band(skin,0,56,28,'suaa')
stamp(skin,9,55,'jj\nhh')
band(skin,0,61,28,'ROYLLGTBVPVBTG')
band(skin,0,62,28,'royllgtbvpvbtg')
band(skin,0,63,28,'AA11')
rect(skin,48,22,8,4,'D');rect(skin,44,26,16,8,'S')
band(skin,44,27,16,'DSSS');band(skin,44,28,16,'ROYLLGTBVPVTGLOY')
band(skin,44,29,16,'royllgtbvpvtgloy');band(skin,44,33,16,'AA11')
rect(skin,44,38,16,4,'I');rect(skin,40,42,24,4,'S')
stamp(skin,44,42,'IKhSSfKI\nIKjADhKI\nIIdSSfII\nUUsAAsUU')
// PNG encoder for palette grids. No filtering or resampling of source textures.
const u32=n=>{const b=Buffer.alloc(4); b.writeUInt32BE(n); return b}
function chunk(type, data=Buffer.alloc(0)){
  let b=Buffer.concat([Buffer.from(type),data])
  return Buffer.concat([u32(data.length),b,u32(crc32(b))])
}
function encode(rows,scale=1){
  const colors=Object.fromEntries(Object.entries(palette).map(([c,v])=>[c,Buffer.from(v.length==6?v+'ff':v,'hex')]))
  const w=rows[0].length*scale,h=rows.length*scale
  const raw=Buffer.alloc(h*(1+w*4))
  rows.forEach((row,y)=>{
    if(row.length*scale!==w)throw Error('bad width')
    row.forEach((c,x)=>{
      for(let i=0;i<scale;i++)for(let j=0;j<scale;j++)
        colors[c].copy(raw,(y*scale+j)*(1+4*w)+1+4*(x*scale+i))
    })
  })
  return Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),
    chunk('IHDR',Buffer.concat([u32(w),u32(h),Buffer.from([8,6,0,0,0])])),
    chunk('IDAT',deflateSync(raw,{level:9})),chunk('IEND')])
}
function save(path,pixels,scale){
  mkdirSync(dirname(path),{recursive:true})
  writeFileSync(path,encode(pixels,scale))
}
const preview=join(root,'verification/redraw')
const names=['block','giver','wand','spawn_egg','potion','fruit',
  'sword','pickaxe','arrow','bow','firework','music',
  'helmet','chestplate','leggings','boots','watch','box',
  'villager','name','texture','wormhole','ring','necklace',
  'back_accessory','head_accessory','hand_accessory','foot_accessory','belt','charm',
  'bow','bow_pulling_0','bow_pulling_1','bow_pulling_2']
const sheet=grid(6*20+2,6*20+2,'2')
palette[':']='8b8b8b'
palette[';']='c6c6c6'
names.forEach((name,i)=>{
  const x=3+20*(i%6), y=3+20*Math.floor(i/6)
  const tile=grid(18,18,':')
  tile[17].fill('6')
  tile[0].fill('1')
  for(let j=1;j<17;j++){tile[j][0]='1';tile[j][17]='6'}
  stamp(sheet,x-1,y-1,tile)
  stamp(sheet,x,y,sprites.get(name))
})
save(join(preview,'items.png'),sheet,8)
const animated=grid(4*18+2,20,'2')
;['bow','bow_pulling_0','bow_pulling_1','bow_pulling_2'].forEach((n,i)=>stamp(animated,2+i*18,2,sprites.get(n)))
save(join(preview,'bow.png'),animated,12)
const uv=grid(132,67,'1')
stamp(uv,1,1,armor);stamp(uv,1,34,legs);stamp(uv,67,1,skin)
save(join(preview,'uv.png'),uv,8)
const forgeOnly=new Set(['villager','name','texture','wormhole','ring','necklace','back_accessory',
  'head_accessory','hand_accessory','foot_accessory','belt','charm'])
if (sprites.size!==33 || sprites.get('block').some(r=>r.includes('.'))) throw Error('Incomplete palette grids')
if(process.argv.includes('--install')){
  for(const project of readdirSync(root).filter(n=>/^AllIsRandom-(Forge|Fabric|NeoForge)-/.test(n))){
    const base=join(root,project,'src/main/resources/assets/all_is_random')
    if(!existsSync(join(base,'models'))) continue
    const forge=project.startsWith('AllIsRandom-Forge-')
    const modern=project.endsWith('-26.1')
    for(const [n,data] of sprites){
      if(!forge && forgeOnly.has(n)) continue
      save(join(base,'textures',n==='block'?'block':'item','random_'+n+'.png'),data)
    }
    if(forge) save(join(base,'textures/entity/random_villager.png'),skin)
    if(modern){
      for(const [slot,pixels] of [['humanoid',armor],['humanoid_leggings',legs],['humanoid_baby',baby]])
        save(join(base,'textures/entity/equipment',slot,'random_armor.png'),pixels)
    }else{
      save(join(base,'textures/models/armor/random_armor_layer_1.png'),armor)
      save(join(base,'textures/models/armor/random_armor_layer_2.png'),legs)
    }
    // Inherit both left- and right-hand transforms from the running game.
    for(const n of ['sword','pickaxe','bow']){
      const json={parent:'minecraft:item/'+(n==='bow'?'bow':'handheld'), textures:{layer0:'all_is_random:item/random_'+n}}
      if(n==='bow' && !modern) json.overrides=[0,.65,.9].map((pull,i)=>({
        predicate:pull?{pulling:1,pull}:{pulling:1},model:'all_is_random:item/random_bow_pulling_'+i
      }))
      writeFileSync(join(base,'models/item/random_'+n+'.json'),JSON.stringify(json,null,2)+'\n')
    }
    console.log(project)
  }
}
