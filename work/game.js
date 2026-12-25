(()=>{
'use strict'
const $=x=>document.getElementById(x), key='epochs.rivervalley.demo.01f'
const start=()=>({r:[0,0,0,0,0],sec:0,tab:0,tech:{},job:null,mill:'',mode:0,flow:0,ran:false,parts:0,mod:false,won:false,wood:0,rock:0,visit:0,puzzle:0,box:0,relic:0,loops:0,log:[],made:0})
let s=start(),disk=true,running=false,confirm
try{let old=JSON.parse(localStorage.getItem(key));if(old?.r?.length===5&&old.tech)s=old}catch{disk=false}
const names=['木材','铁锭','黏土','齿轮','铸件'],color=['#d99754','#e1e1d9','#e9865e','#edbe61','#99cebb'],tabs=['工坊','研发','探索','奇观']
const cost=c=>c.map((v,i)=>v?names[i]+' ×'+v:'').filter(Boolean).join('　')
const lacks=c=>cost(c.map((v,i)=>Math.max(0,v-s.r[i])))
function change(c,m=1){c.forEach((v,i)=>s.r[i]+=v*m)}
const fmt=t=>String(Math.floor(t/60)).padStart(2,'0')+'∶'+String(t%60).padStart(2,'0')
function store(){try{localStorage.setItem(key,JSON.stringify(s))}catch{disk=false}
$('saveinfo').textContent=disk?'当前浏览器自动存档 · 重开会清除本局进度。':'此浏览器未开放本地存储，请在关闭页面前完成试玩。'}
function msg(t){s.log.unshift(fmt(s.sec)+'　'+t);s.log.length=Math.min(s.log.length,15);$('flash').textContent=t;$('log').textContent='';s.log.forEach(x=>{let li=document.createElement('li');li.textContent=x;$('log').append(li)})}
const study={
 mech:['机械传动',[2,1],8,'学会手摇齿轮，解锁两种自然动力。'],
 clay:['陶瓷铸造',[1,0,3],9,'用陶模把铁加工成铸件。'],
 water:['水力机械',[4,1,0,1],10,'河岸水车每 4 秒加工一件。'],
 wind:['风力机械',[5,0,0,1],10,'山坡风车每 7 秒加工两件，可单件收尾。'],
 steam:['蒸汽原理',[0,2,0,1,1],12,'也可在村庄录入此项图纸。'],
 plan:['百工之门',[0,0,0,2,1],14,'自主研究，取得三段结构投影。'],
 core:['时代升级模块',[0,0,0,1,1],10,'自主研究，解锁模块装配。']
}
const casts=[[1,1],[0,1,2]],pieces=[['木石门架',[8,0,0,2]],['试验锅炉',[0,2,0,0,3]],['齿轮拱顶',[0,0,3,2,1]]]
const ready=()=>s.tech.mech&&s.tech.clay&&s.ran
function need(k){if(!s.bench)return '需研发台'
 if(['wind','water'].includes(k)&&!s.tech.mech)return '需机械传动'
 if(['steam','plan'].includes(k)&&!ready())return !s.tech.clay?'需陶瓷铸造':'需自动生产一次'
 if(k==='plan'&&!s.tech.steam)return '需蒸汽原理'
 if(k==='core'&&!s.tech.plan)return '需奇观技术'
 return ''}
function objective(){
 const t=s.tech,j=s.job?.k
 if(s.won)return ['蒸汽时代已开启','可以继续试用工坊，或重开尝试另一条路线。',3]
 if(!s.bench)return ['搭一座研发台','先伐木和采矿各一次，再到工坊装配。',0]
 if(!t.mech)return j==='mech'?['研究进行中','趁这段时间采集，或去聚落拿图纸。',2]:['研究机械传动','在研发页提交木材和铁锭。',1]
 if(!s.made&&!s.r[3])return ['手摇一枚齿轮','在工坊把木材与铁锭加工成齿轮。',0]
 if(!t.water&&!t.wind)return ['水车或风车，选一种','研究自然动力。等待时可去旧泵站取回遗物。',j?2:1]
 if(!s.mill)return ['建造动力设备','在工坊装配已研究的水车或风车。',0]
 if(!s.ran)return ['让机器实际工作一次','开启自动制齿，至少留 1 木材和 1 铁锭。',0]
 if(!t.clay)return ['研究陶瓷铸造','掌握两种零件的工艺。研发时可继续采集。',1]
 if(!t.steam)return ['掌握蒸汽原理','可以自主研究，也可去探索页从学者处取得图纸。',s.visit?2:1]
 if(!t.plan)return ['研究百工之门','需要 2 齿轮、1 铸件。可以切换产线，或手工补足。',j?0:1]
 if(s.parts<3)return ['建造百工之门　'+s.parts+' / 3','按门架、锅炉、拱顶的顺序施工。研发页可同时研究模块。',3]
 if(!t.core)return ['研究升级模块','去研发页完成最后一项核心科研。',1]
 return [s.mod?'准备点火':'装配升级模块',s.mod?'启动蒸汽试验，安装模块，完成晋升。':'在奇观页提交制造材料。',3]}
function go(i){s.tab=i;paint();store()}
const cycle=()=>Math.max(2,(s.mill==='wind'?7:4)-(s.relic===2?2:0))
function every(){
 $('wood').disabled=s.wood>s.sec;$('rock').disabled=s.rock>s.sec
 $('clock').textContent=fmt(s.sec)
 $('job').innerHTML=s.job?'<b>'+study[s.job.k][0]+'</b>　剩余 '+s.job.t+' 秒<progress value="'+(s.job.full-s.job.t)+'" max="'+s.job.full+'"></progress>':'研发空闲　·　'+Object.keys(s.tech).length+' 项技术已掌握'
 const miss=s.mode?lacks(casts[s.mode-1]):''
 $('line').innerHTML=!s.mill?'动力　手动加工 · 无需燃料':'<b>'+(s.mill==='wind'?'风车':'水车')+'</b>　'+(!s.mode?'已停机':(miss?'缺 '+miss+'，进度保留':'生产'+names[s.mode+2]+' · '+(cycle()-s.flow)+' 秒后出料'))+(s.relic===2?'　遗物生效':'')
 $('scene').classList.toggle('sleep',!s.mill||!s.mode||!!miss||s.mill==='wind')
}
function paint(){
 every();$('resources').innerHTML=names.map((n,i)=>'<span><i style="--c:'+color[i]+'"></i>'+n+' <b>'+s.r[i]+'</b></span>').join('')
 $('era').textContent=s.won?'T1 蒸汽工业':'T0 河谷工坊'
 let [goal,desc,where]=objective()
 $('goal').innerHTML='<div><b>'+goal+'</b><p>'+desc+'</p></div><button id="goto">'+tabs[where]+' ↗</button>'
 $('goto').onclick=()=>{go(where);if(innerWidth<800)$('tabs').scrollIntoView({block:'center'})}
 let gate=s.tab===3||s.won
 $('scene').firstElementChild.toggleAttribute('hidden',gate);$('scene').firstElementChild.style.display=gate?'none':'block'
 $('gate').toggleAttribute('hidden',!gate);$('weather').textContent=gate?(s.won?'门已开启':'投影 · '+s.parts+'/3'):(s.mill==='wind'?'山坡风车接入':s.mill?'河岸水车接入':'河谷 · 待建设')
 for(let i=0;i<3;i++)$('pg'+i).style.opacity=s.parts>i?1:.21
 $('portal').style.opacity=s.won?1:0
 $('tabs').innerHTML=tabs.map((n,i)=>'<button id="t'+i+'" class="'+(i===s.tab?'here':'')+'">'+n+'</button>').join('')
 tabs.forEach((_,i)=>$('t'+i).onclick=()=>go(i))
 let panel=$('actions');panel.textContent=''
 function row(id,name,info,c,button,fn,lock='',done=false){
 let box=document.createElement('div');box.className='action'
 let missing=lacks(c)
 box.innerHTML='<div><b>'+name+'</b><p>'+info+'</p>'+(!done&&c.length?'<div class="cost">'+(missing?'还缺 '+missing:'消耗 '+cost(c))+'</div>':'')+'</div>'
 if(done||lock){let mark=document.createElement('span');mark.className=done?'end':'wait';mark.textContent=done?'✓ '+done:lock;box.append(mark)}
 else{let b=document.createElement('button');b.id=id;b.textContent=button;b.disabled=!!missing;b.onclick=()=>{if(!running||lacks(c))return;change(c,-1);fn();store();paint()};box.append(b)}panel.append(box)}
 const t=s.tech
 if(s.tab===0){
 row('bench','手工业研发台','首次装配后，可在研发页选项目。',[4,2],'装配',()=>{s.bench=true;msg('研发台就绪。去研发页研究机械传动。')},'',s.bench&&'已装配')
 function manual(i){row('hand'+i,'手动加工 · '+names[i+3],'手摇完成一件，机器运行时也能用。',casts[i],'加工',()=>{s.r[i+3]++;if(!i)s.made++;msg(names[i+3]+' ＋1')},t[i?'clay':'mech']?'':i?'需陶瓷铸造':'需机械传动')}
 manual(0);manual(1)
 if(!s.mill)for(let k of ['water','wind'])row('build'+k,k==='wind'?'山坡风车':'河岸水车',study[k][3]+' 两者选建一台。',k==='wind'?[6,1]:[4,2],'建造',()=>{s.mill=k;s.mode=1;msg('开始自动制齿。备好木材与铁锭。')},t[k]?'':'需对应研究')
 else for(let i of [1,2,0])row('mode'+i,['停机','自动制齿','自动铸造'][i],i?'每件耗 '+cost(casts[i-1])+'，缺料暂停。':'切换目标会重计当前批次时间，不扣在制原料。',[],'切换',()=>{s.mode=i;s.flow=0;msg(i?'已切换生产目标。':'产线暂停。')},i===2&&!t.clay?'需陶瓷铸造':'',s.mode===i&&'当前')
 }else if(s.tab===1){
 for(let [k,[name,c,tm,info]] of Object.entries(study)){
 if((k==='wind'&&t.water)||(k==='water'&&t.wind))continue
 row('rs'+k,name+' · '+tm+' 秒',info,c,'研究',()=>{s.job={k,t:tm,full:tm};msg('已提交材料。可切到其他页面继续操作。')},s.job?(s.job.k===k?'研发中':'队列占用'):need(k),t[k]&&'已掌握')}
 }else if(s.tab===2){
 row('visit','山村图书馆','学者愿意用两份木材换一张蒸汽原理图纸。',[2],'换取',()=>{s.visit=1;msg('获得蒸汽原理图纸，请在下方录入。')},s.job?.k==='steam'?'研究中':'',t.steam?'已学会':s.visit&&'已获得')
 if(s.visit&&!t.steam)row('scan','便携终端','直接学会蒸汽原理。仍需动力生产记录与铸造技术。',[],'录入',()=>{t.steam=true;msg('图纸已录入，无需再次研究此项。')},s.job?.k==='steam'?'研究中':'')
 row('bridge','旧泵站 · 进水闸','先放水，再转动飞轮。闸门已锈死，需要 1 个铁锭修补。',[0,1],'开闸',()=>{s.puzzle=1;msg('听见了水声。转动飞轮打开内室。')},'',s.puzzle>0&&'已通水')
 row('wheel','旧泵站 · 飞轮','解开机关后可拿走普通物资和首通遗物。',[],'转动',()=>{s.puzzle=2;msg('内室已开启。')},s.puzzle?'':'需开闸',s.puzzle>=2&&'已解开')
 if(s.puzzle>=2){
 row('cache','补给箱','内含 4 木材、3 铁锭和 3 黏土。',[],'取走',()=>{s.box=1;change([4,3,3]);msg('普通补给入库。')},'',s.box&&'已拿取')
 row('loot','唯一遗物 · 回澜轮','接入后每批用时缩短 2 秒，只能取一次。',[],'取走',()=>{s.relic=1;msg('取得回澜轮，可以接入产线。')},'',s.relic&&'已领取')
 row('return','归返石碑','回到入口，复原机关和普通补给，保留遗物领取记录。',[],'归返',()=>{s.puzzle=0;s.box=0;s.loops++;msg('回到入口。普通补给已重置。')},s.relic?'':'需取遗物')}
 if(s.relic)row('attach','回澜轮 · 实物 1 件','可拆卸，不能复制。',[],s.relic===1?'接入':'卸下',()=>{s.relic=s.relic===1?2:1;s.flow=Math.min(s.flow,cycle()-1);msg(s.relic===2?'回澜轮运转中。':'遗物已收回。')},s.mill?'':'需动力设备')
 }else{
 pieces.forEach(([name,c],i)=>row('part'+i,'0'+(i+1)+'　'+name,'结构投影 · 第 '+(i+1)+' 段',c,'施工',()=>{s.parts++;msg(name+' 已就位。')},!t.plan?'需奇观技术':s.parts<i?'需上一段':'',s.parts>i&&'已建造'))
 row('module','蒸汽工业核心模块','研发完成后还需单独装配。',[0,2,0,2,1],'装配',()=>{s.mod=true;msg('模块已就绪。')},t.core?'':'需模块研究',s.mod&&'已装配')
 row('fire','蒸汽试验','结构完整后安装核心，开启下一时代。',[],'点火',()=>{s.won=true;msg('百工之门开启，试玩完成。');popup('蒸汽时代开启','用时 '+fmt(s.sec)+'，自动加工 '+s.auto+' 件。'+(s.visit?'你从村里取得了蒸汽图纸。':'你独立研究了蒸汽原理。')+' 试玩在此收尾，欢迎回看工坊或重开尝试另一条路线。')},s.parts<3?'结构未齐':!s.mod?'缺模块':'',s.won&&'已晋升')
 }}
function tick(){
 if(!running||document.hidden||$('pop').open)return
 s.sec++;let dirty=false
 if(s.job&&--s.job.t<=0){let k=s.job.k;s.tech[k]=true;s.job=null;msg('研究完成 · '+study[k][0]);dirty=true}
 if(s.mode&&s.mill&&!lacks(casts[s.mode-1])&&++s.flow>=cycle()){
 let n=0,c=casts[s.mode-1];s.flow=0;while(n<(s.mill==='wind'?2:1)&&!lacks(c)){change(c,-1);s.r[s.mode+2]++;n++}
 s.ran=true;s.auto=(s.auto||0)+n;dirty=true
 if(s.auto===n)msg('首次自动加工完成！已记录生产里程碑。')}
 if(dirty)paint();else every();store()
}
for(let [id,c] of [['wood',[6]],['rock',[0,4,3]]])$(id).onclick=()=>{if(!running||s[id]>s.sec)return;s[id]=s.sec+2;change(c);msg(id==='wood'?'木材 ＋6':'铁锭 ＋4，黏土 ＋3');paint();store()}
function popup(t,d,fn){confirm=fn;$('popTitle').textContent=t;$('popText').textContent=d;$('no').hidden=!fn;$('ok').textContent=fn?'确认重开':'继续';$('pop').showModal()}
$('no').onclick=()=>$('pop').close();$('ok').onclick=()=>{$('pop').close();if(confirm)confirm()}
$('reset').onclick=e=>{e.preventDefault();popup('重开河谷？','当前试玩的库存、科技和建筑记录将被清空。',()=>{s=start();msg('前往河岸，先采集两类资源。');paint();store()})}
$('pause').onclick=e=>{e.preventDefault();popup('生产已暂停','研究、自动加工和采集冷却都已暂停。关闭说明即可继续。')}
function route(){running=location.hash==='#play';$('book').hidden=running;$('game').hidden=!running
 if(running){window.scrollTo(0,0);msg(s.sec?'已恢复进度。':'先伐木、采矿各一次，再装配研发台。');paint();store()}
 else if(location.hash)document.getElementById(location.hash.slice(1))?.scrollIntoView()}
addEventListener('hashchange',route);route();setInterval(tick,1000)
})()
