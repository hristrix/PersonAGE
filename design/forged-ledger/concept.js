/* Local, dependency-free design prototype. No server calls or game-save writes. */
const $ = (selector) => document.querySelector(selector);
const esc = (value) => String(value).replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const icon = (name, cls = '') => `<img class="${cls}" src="assets/${name}.png" alt="">`;
const state = {
  page: 'skills', lang: 'en', spec: 0, activeSpec: 0, second: false, selected: [1, 1],
  skills: [[15, 7, 0, 0, 0, 0], [15, 0, 6, 0, 0, 0]],
  savedSkills: [[15, 7, 0, 0, 0, 0], [15, 0, 6, 0, 0, 0]],
  stats: [9, 3, 10, 3], savedStats: [9, 3, 10, 3], journal: 'quests', questPage: 0,
  accepted: [true,true,true,false,false,false], claimed: [],
  creationStep: 0, name: 'Marin of the Vale', height: 175, primary: 'WARRIOR', secondary: 'MINER', zone: 0, closed: false
};
const original = structuredClone(state);
const t = (key, fallback = key) => (NATIVE[state.lang][key] || fallback).replaceAll('%%', '%');
const sum = a => a.reduce((n, x) => n + x, 0);
const skillPoints = () => 28 - sum(state.skills[state.spec]);
const statPoints = () => 28 - sum(state.stats);
const pending = () => JSON.stringify(state.skills) !== JSON.stringify(state.savedSkills) || JSON.stringify(state.stats) !== JSON.stringify(state.savedStats);
const tabs = [
  ['combat','iron_sword','personage.tab.combat','Combat profile'],
  ['skills','enchanted_book','personage.tab.skills','Skills'],
  ['city','golden_helmet','personage.tab.city','City'],
  ['journal','writable_book','personage.tab.journal','Journal']
];
const sprites = {
  WARRIOR: [['iron_sword','rabbit_foot','iron_chestplate'],['iron_axe','diamond_sword','fermented_spider_eye','feather','blaze_powder'],['bow','arrow','fermented_spider_eye','leather_boots','spectral_arrow']],
  MINER: [['stone_pickaxe','feather','iron_ingot'],['iron_pickaxe','golden_pickaxe','iron_ingot','diamond','experience_bottle'],['mace','iron_ingot','ghast_tear','iron_chestplate','golden_axe']]
};
function render() {
  document.documentElement.lang = state.lang === 'bg' ? 'bg' : 'en';
  $('#character-name').textContent = state.name;
  $('#character-meta').innerHTML = `${esc(t('personage.profession.warrior'))} <span>/</span> ${esc(t('personage.profession.miner'))} <span>·</span> ${state.height} cm`;
  $('#navigation').innerHTML = `<span class="nav-label">YOUR STORY</span>${tabs.map(([id, art, key, label]) => `<button data-page="${id}" class="${state.page === id ? 'active' : ''}" aria-current="${state.page === id ? 'page' : 'false'}" title="${esc(t(key,label))}">${icon(art)}<span>${esc(t(key,label))}</span></button>`).join('')}<div class="nav-bottom">PERSONAGE<strong>A life beyond survival.</strong>RP DOSSIER / 028</div>`;
  $('#creation-toggle').textContent = state.page === 'creation' ? 'Return to dossier' : 'Character creation';
  if (state.closed) {
    $('#workspace').innerHTML = `<div class="closed-state"><p class="eyebrow">DOSSIER CLOSED</p><h2>Your story continues.</h2><p>Draft points were saved in this demo session.</p><button class="primary" data-action="reopen">Open dossier <kbd>K</kbd></button></div>`;
  } else {
    ({skills: renderSkills, combat: renderStats, city: renderCity, journal: renderJournal, creation: renderCreation}[state.page])();
  }
  $('#status').textContent = pending() ? '◆ Pending points · save with K or close' : 'Local concept · explore the dossier';
}
function heading(title, subtitle, points) {
  return `<div class="section-title"><div><h2>${esc(title)}</h2><p>${esc(subtitle)}</p></div>${points !== undefined ? `<div class="point-badge"><b>${points}</b> points available</div>` : ''}</div>`;
}
function skillData(lane, tier) {
  const role = state.second ? 'MINER' : 'WARRIOR';
  const firstRow = NATIVE.trees.findIndex(row => row[0] === role);
  const key = NATIVE.trees[firstRow + (lane === 2 ? 1 : 0)][lane === 0 ? 4 + tier : 7 + tier];
  const text = t(key), parts = text.split('\n');
  const laneName = lane === 0 ? 'Shared skills' : t(NATIVE.trees[firstRow + lane - 1][1]);
  const title = parts.length > 1 ? parts[0] : `${laneName} · ${['I','II','III','IV','V'][tier]}`;
  const description = parts.length > 1 ? parts.slice(1).join(' ') : text;
  const start = tier === 4 ? 20 : 1 + tier * 5;
  const capacity = tier === 4 ? 1 : lane !== 0 && tier === 3 ? 4 : 5;
  const index = lane + (state.second ? 3 : 0);
  const total = state.skills[state.spec][index];
  const rank = Math.max(0, Math.min(capacity, total - start + 1));
  return {role, laneName, title, description, start, capacity, index, total, rank, art: sprites[role][lane][tier]};
}
// Mirrors the native Warrior/Miner allocation constraints. This demo does not model other class trees.
function validSkills(s) {
  const secondary = sum(s.slice(3));
  return s.every(x => x >= 0 && x <= 20) && sum(s) <= 28 && s[0] <= 15 && s[3] <= 15
    && (!s[1] && !s[2] || s[0] === 15) && (!s[4] && !s[5] || s[3] === 15)
    && (!s[4] || !s[5]) && (!secondary || sum(s.slice(0,3)) >= 25 && secondary <= 25);
}
function canChange(lane, tier, delta) {
  const d = skillData(lane,tier), next = [...state.skills[state.spec]];
  if (delta > 0 && !(d.total + 1 >= d.start && d.total < d.start + d.capacity - 1)) return false;
  if (delta < 0 && !(d.total >= d.start && d.total < d.start + d.capacity)) return false;
  next[d.index] += delta;
  return next[d.index] >= state.savedSkills[state.spec][d.index] && validSkills(next);
}
function detailHtml() {
  const d=skillData(...state.selected), available=canChange(...state.selected,1);
  return `${icon(d.art,'detail-icon')}<div class="description"><h3>${esc(d.title)}<span class="detail-state">RANK ${d.rank} / ${d.capacity}</span></h3><p>${esc(d.description)}</p>${state.second && sum(state.skills[state.spec].slice(0,3))<25?'<p>Requires 25 points in your main tree.</p>':''}</div><div class="detail-actions"><button data-action="refund" ${canChange(...state.selected,-1)?'':'disabled'} title="Refund an uncommitted point">−</button><button class="primary" data-action="invest" ${available?'':'disabled'}>${available?'Invest +1':d.rank===d.capacity?'Mastered':'Locked'}</button></div>`;
}
function inspectNode(node) {
  state.selected=node.dataset.node.split(',').map(Number);
  document.querySelectorAll('.skill-node').forEach(button=>{const selected=button===node;button.classList.toggle('selected',selected);button.setAttribute('aria-pressed',String(selected));});
  $('.skill-detail').innerHTML=detailHtml();
}
function renderSkills() {
  const role = state.second ? 'miner' : 'warrior';
  const small = matchMedia('(max-width:480px)').matches;
  const x = small ? [[20,50,80],[10,30,50,70,90],[10,30,50,70,90]] : [[6,17,28],[43,55,67,79,92],[43,55,67,79,92]];
  const y = small ? [20,49,81] : [51,26,78];
  let nodes = '';
  for (let lane=0; lane<3; lane++) for (let tier=0; tier<(lane === 0 ? 3 : 5); tier++) {
    const d = skillData(lane,tier), available = canChange(lane,tier,1);
    const status = d.rank === d.capacity ? 'complete' : available ? 'available' : 'locked';
    const selected = state.selected[0] === lane && state.selected[1] === tier;
    nodes += `<button class="skill-node ${selected?'selected':''} ${tier===4?'ultimate':''}" data-node="${lane},${tier}" data-state="${status}" style="left:${x[lane][tier]}%;top:${y[lane]}%" aria-label="${esc(d.title)}, ${d.rank} / ${d.capacity}, ${status}" aria-pressed="${selected}" title="${esc(d.title)} · ${d.rank}/${d.capacity}">${icon(d.art)}<span class="ranks">${Array.from({length:d.capacity},(_,i)=>`<i class="${i<d.rank?'filled':''}"></i>`).join('')}</span>${status==='locked'?'<span class="lock" aria-hidden="true">×</span>':''}</button>`;
  }
  const line = small ? 'M20 20 H80 M50 20 V36 H10 V49 H90 M50 36 V67 H10 V81 H90' : 'M6 51 H35 V26 H92 M35 51 V78 H92';
  const earned = small ? 'M20 20 H80 M50 20 V36 H10 V49 H30' : 'M6 51 H35 V26 H55';
  $('#workspace').innerHTML = heading(t('personage.tab.skills','Skills'),`${t('personage.profession.'+role)} · shape your path`,skillPoints()) + `
    <div class="toolbar"><div class="segmented" aria-label="Class tree"><button data-tree="main" class="${!state.second?'active':''}" aria-pressed="${!state.second}">Main</button><button data-tree="second" class="${state.second?'active':''}" aria-pressed="${state.second}">Second</button></div><div class="segmented" aria-label="Specialization"><button data-spec="0" class="${state.spec===0?'active':''}" aria-pressed="${state.spec===0}">Spec I</button><button data-spec="1" class="${state.spec===1?'active':''}" aria-pressed="${state.spec===1}">Spec II</button></div>${state.spec===state.activeSpec?'<span class="active-spec">Active specialization</span>':'<button data-action="activate" style="font-size:10px;margin-left:auto">Activate specialization</button>'}</div>
    <div class="skill-canvas"><svg class="tree-lines" viewBox="0 0 100 100" preserveAspectRatio="none" aria-hidden="true"><path d="${line}"/>${!state.second?`<path class="earned" d="${earned}"/>`:''}</svg><span class="lane-label shared">SHARED SKILLS</span><span class="lane-label upper">${esc(skillData(1,0).laneName.toUpperCase())}</span><span class="lane-label lower">${esc(skillData(2,0).laneName.toUpperCase())}</span>${nodes}</div>
    <div class="tree-legend"><span>Invested</span><span>Available</span><span>Locked</span><span class="right-hint">Click +1 · right-click −1 · scroll ±</span></div>
    <div class="skill-detail">${detailHtml()}</div>`;
}
function renderStats() {
  const entries = [['STR','str','iron_sword',11],['AGI','agi','bow',3],['VIT','vit','iron_chestplate',5],['WIT','wit','totem_of_undying',3]];
  $('#workspace').innerHTML = heading(t('personage.tab.combat','Combat profile'),'The foundations of your character.',statPoints()) + `<div class="stats-grid">${entries.map(([abbr,key,art,base],i)=>`<article class="stat-card"><div class="stat-top">${icon(art)}<div><small>${abbr}</small><h3>${esc(t('personage.stat.'+key))}</h3></div></div><div class="stat-value"><strong>${base+state.stats[i]}</strong><div class="stepper"><button data-stat="${i},-1" aria-label="Undo ${abbr} point" ${state.stats[i]>state.savedStats[i]?'':'disabled'}>−</button><button data-stat="${i},1" aria-label="Add ${abbr} point" ${statPoints()>0&&state.stats[i]<50?'':'disabled'}>+</button></div></div><p>${base} base + ${state.stats[i]} allocated${state.stats[i]>state.savedStats[i]?' · pending':''}</p></article>`).join('')}</div><div class="info-strip">Spend your available main points. You can undo new allocations before closing the dossier.</div>`;
}
function renderCity() {
  $('#workspace').innerHTML = heading(t('personage.tab.city','City'),'A place to belong. A place to build.') + `<div class="city-banner">${icon('golden_helmet')}<div><span class="eyebrow">CITY REGISTRY</span><h3>Veliko Tarnovo</h3><p>Your post: Consul · City colour: Dark aqua</p></div><div class="city-seal"><b>4 <span style="color:var(--muted);font-size:16px">/ 5</span></b>citizens · 1 free place</div></div><div class="city-actions">${[['invite','Invite citizen','Welcome someone nearby'],['people','Population','4 citizens · invitations · history'],['edit','Edit city','Name and city colour'],['votes','Votes & elections','1 open poll'],['transfer','Hand over power','Choose your successor'],['abdicate','Abdication','Step down as consul']].map(([id,title,sub])=>`<button data-city="${id}">${title}<small>${sub}</small></button>`).join('')}</div><div class="notice"><div><strong>The next chapter of our city</strong><p>Open poll: Where should we build the meeting hall?</p></div><button data-city="votes">View poll →</button></div><div class="danger-row"><button class="danger" data-city="leave">Leave city</button><button class="danger" data-city="disband">Disband city</button></div>`;
}
function renderJournal() {
  const quests = [
    ['personage.quest.warrior.0','iron_sword',3,5],['personage.quest.warrior.6','iron_pickaxe',18,24],['personage.quest.miner.3','iron_ingot',42,64],
    ['personage.quest.warrior.7','iron_axe',12,16],['personage.quest.miner.9','book',4,8],['personage.quest.warrior.4','arrow',1,3]
  ];
  const questView = `<p class="journal-summary">Quests 1 / 5 completed · ${state.accepted.filter(Boolean).length} active</p><div class="quest-list">${quests.slice(state.questPage*3,state.questPage*3+3).map(([key,art,current,total],row)=>{const index=state.questPage*3+row,accepted=state.accepted[index],done=index===4;return `<article class="quest">${icon(art)}<div><h3>${esc(t(key))}</h3><div class="meter"><i style="width:${done?100:accepted?current/total*100:0}%"></i></div><p><span>${done?'Complete':accepted?'Active quest':'Available quest'}</span><span>${done?total:accepted?current:0} / ${total}</span></p></div><div class="reward">+7,200<small>RP XP</small><button data-quest="${index}" ${done||!accepted&&state.accepted.filter(Boolean).length>=4?'disabled':''}>${esc(t('personage.journal.'+(done?'done':accepted?'abandon':'accept')))}</button></div></article>`}).join('')}</div><div class="pagination"><button data-quest-page="0" ${state.questPage===0?'disabled':''}>←</button><span>Page ${state.questPage+1} of 2</span><button data-quest-page="1" ${state.questPage===1?'disabled':''}>→</button></div>`;
  const xpView = `<p class="journal-summary">XP ×3 · No daily limit</p><table class="xp-table"><thead><tr><th>SOURCE</th><th>EARNED TODAY</th><th style="text-align:right">PENDING XP</th></tr></thead><tbody>${[['quest',7200,7200],['job',912,114],['mining',684,57],['playtime',1710,57],['dungeon',0,0]].map(([source,earned,amount])=>{const pending=state.claimed.includes(source)?0:amount;return `<tr><td>${esc(t('personage.xp_source.'+source))}</td><td>${earned.toLocaleString()}<small>No daily limit</small></td><td><button data-claim="${source}" ${pending?'':'disabled'} title="${source==='quest'?'Includes sample starter bonus':''}">${pending?'Claim '+pending.toLocaleString():esc(t('personage.journal.no_xp'))}</button></td></tr>`}).join('')}</tbody></table><div class="info-strip">Play 0h 45m 0s · Quests 1 / 5<br><span style="color:var(--green)">Starter bonus included in pending XP · sample values</span></div>`;
  $('#workspace').innerHTML = heading(t('personage.tab.journal','Journal'),'Small deeds. A lasting story.') + `<div class="toolbar"><div class="segmented"><button data-journal="xp" class="${state.journal==='xp'?'active':''}">XP</button><button data-journal="quests" class="${state.journal==='quests'?'active':''}">Quests</button></div><span class="active-spec">Daily reset · 04:00 server time</span></div>${state.journal==='quests'?questView:xpView}`;
}
const zones = ['Centre I','N I','NE I','E I','SE I','S I','SW I','W I','NW I','Centre II','N II','NE II','E II','SE II','S II','SW II','W II','NW II'];
function renderCreation() {
  let content;
  if (state.creationStep===0) content = `<div class="creation-fields"><label>Character name<input id="name-input" value="${esc(state.name)}" minlength="3" maxlength="28" autocomplete="off"></label><label>Height · cm<input id="height-input" type="number" value="${state.height}" min="160" max="200" step="1"></label></div><div class="creation-help"><span class="eyebrow">BEGIN YOUR STORY</span><p style="margin-top:9px">Choose a name for your roleplay character and a height between 160 and 200 cm. Your identity follows you through the world.</p></div>`;
  else if (state.creationStep===1) content = `<p style="color:var(--muted);font-size:11px;margin-bottom:12px">Primary class</p><div class="classes">${NATIVE.trees.filter(r=>r[0]).map(r=>`<button data-class="${r[0]}" class="${state.primary===r[0]?'active':''}">${esc(t('personage.profession.'+r[0].toLowerCase()))}</button>`).join('')}</div><label style="display:block;font-size:11px;color:var(--muted);margin-top:16px">Second class<select id="second-class">${NATIVE.trees.filter(r=>r[0]&&![state.primary,'NOBLE','BARD'].includes(r[0])).map(r=>`<option value="${r[0]}" ${r[0]===state.secondary?'selected':''}>${esc(t('personage.profession.'+r[0].toLowerCase()))}</option>`).join('')}</select></label><div class="info-strip">Warrior base profile: <button data-action="warrior-mode" style="padding:3px 9px;font-size:10px" id="warrior-mode">Melee / Ranged preview</button></div>`;
  else content = `<div class="map-layout"><div class="map" aria-label="Illustrative start zone map">${zones.map((label,i)=>{const a=((i<9?i:i-9)-1)*Math.PI/4-Math.PI/2;const radius=i<9?22:43;const x=i===0?48:i===9?54:50+Math.cos(a)*radius;const y=i===0?51:i===9?56:50+Math.sin(a)*radius;return `<button data-zone="${i}" title="${label}" aria-label="${label}" class="${i===state.zone?'active ':''}${i>8?'outer':''}" style="left:${x}%;top:${y}%">${label}</button>`}).join('')}</div><div class="map-aside"><span class="eyebrow">YOUR FIRST CHAPTER</span><h3>${zones[state.zone]}</h3><p>${esc(state.name)}</p><p>${state.height} cm</p><p>${esc(t('personage.profession.'+state.primary.toLowerCase()))} / ${esc(t('personage.profession.'+state.secondary.toLowerCase()))}</p><p style="margin-top:12px;font-size:10px">Illustrative atlas. Pick a marker to choose your start zone.</p></div></div>`;
  $('#workspace').innerHTML = heading('Create your character','Identity, calling, and a place to begin.') + `<div class="creation-steps">${['I · Identity','II · Classes','III · Start zone'].map((name,i)=>`<button data-step="${i}" class="${i===state.creationStep?'active':''}">${name}</button>`).join('')}</div>${content}<div class="creation-actions"><button data-step="${Math.max(0,state.creationStep-1)}" ${state.creationStep===0?'disabled':''}>← Back</button><button class="primary" ${state.creationStep<2?`data-step="${state.creationStep+1}"`:'data-action="create"'}>${state.creationStep<2?'Continue →':'Create character'}</button></div>`;
}
function showModal(title, body) {
  $('#modal-body').innerHTML = `<span class="eyebrow">LOCAL CONCEPT PREVIEW</span><h2 style="margin-top:8px">${esc(title)}</h2>${body}`;
  $('#modal').showModal();
}
function cityModal(action) {
  const examples = {
    invite: ['Invite citizen','<p>Nearby players · within 20 blocks</p><div class="modal-list"><p><strong>Elena</strong> · 8 blocks <button data-modal-result="Demo invitation prepared for Elena.">Invite</button></p><p><strong>Borislav</strong> · 14 blocks <button data-modal-result="Demo invitation prepared for Borislav.">Invite</button></p></div>'],
    people: ['Population','<div class="modal-list"><p><strong>Marin</strong> · Consul · online</p><p><strong>Elena</strong> · Citizen · online</p><p><strong>Borislav</strong> · Citizen · offline</p><p><strong>Kalina</strong> · Citizen · offline</p></div><button data-modal-result="Invitations: no pending invitations in this example.">Invitations</button> <button data-modal-result="History: Elena joined the city. Example record.">History</button><p>Native population actions, paging, and permissions remain required in implementation.</p>'],
    edit: ['Edit city','<label>City name<input value="Veliko Tarnovo" maxlength="28"></label><label style="display:block;margin-top:12px">City colour<select><option>Dark aqua</option><option>Gold</option><option>Dark green</option><option>White</option></select></label><p>Colour selector treatment only. Native implementation keeps all 16 server colours.</p><button class="primary" data-modal-result="City edit preview complete. No server changes.">Preview changes</button>'],
    votes: ['Votes & elections','<p>Where should we build the meeting hall?</p><div class="modal-list"><p>Riverside · 2 votes <button data-modal-result="Demo vote: Riverside.">Vote</button></p><p>Town square · 1 vote <button data-modal-result="Demo vote: Town square.">Vote</button></p></div><button data-modal-result="New poll preview: question, up to 4 choices, and duration. Native validation retained.">Create poll</button> <button data-modal-result="Archive preview: paginated completed polls and results.">Archive</button> <button data-modal-result="Election preview: candidates, votes, and the server deadline.">Election</button>'],
    transfer: ['Hand over power','<p>Select a nearby citizen. The native acceptance deadline and range checks remain in effect.</p><select aria-label="Successor"><option>Elena · 8 blocks away</option></select><button class="primary" data-modal-result="Transfer offer preview. The citizen has 120 seconds to accept in the native game.">Preview transfer offer</button>'],
    abdicate: ['Abdicate as consul?','<p>This would relinquish your post. The native confirmation flow is preserved.</p><button class="danger" data-modal-result="Abdication preview complete. No city was changed.">Confirm preview</button>'],
    leave: ['Leave Veliko Tarnovo?','<p>This would leave your current city. Native role restrictions and server checks still apply.</p><button class="danger" data-modal-result="Leave-city preview complete. No city was changed.">Confirm preview</button>'],
    disband: ['Disband Veliko Tarnovo?','<p>The final native screen must explain the city-wide effect and retain explicit confirmation.</p><button class="danger" data-modal-result="Disband preview complete. No city was changed.">Confirm preview</button>']
  };
  showModal(...examples[action]);
}
function changeSkill(delta) {
  if (!canChange(...state.selected,delta)) return;
  state.skills[state.spec][skillData(...state.selected).index] += delta;
  render();
}
function closeDossier() {
  state.savedSkills = structuredClone(state.skills); state.savedStats = [...state.stats]; state.closed = true; render();
}
function captureIdentity() {
  if (!$('#name-input')) return true;
  const name = $('#name-input').value.trim(), height = Number($('#height-input').value);
  if (name.length<3 || name.length>28 || !Number.isInteger(height) || height<160 || height>200) {
    $('#status').textContent = 'Enter a 3–28 character name and a height from 160–200 cm.';
    return false;
  }
  state.name=name; state.height=height; return true;
}
document.addEventListener('click', event => {
  const b = event.target.closest('button'); if (!b || b.disabled) return;
  if (b.dataset.page) {state.page=b.dataset.page;state.closed=false;render();}
  if (b.dataset.tree) {state.second=b.dataset.tree==='second';state.selected=[0,0];render();}
  if (b.dataset.spec) {state.spec=Number(b.dataset.spec);render();}
  if (b.dataset.node) {inspectNode(b);changeSkill(1);const node=$(`[data-node="${b.dataset.node}"]`);node?.focus({preventScroll:true});}
  if (b.dataset.stat) {const [i,delta]=b.dataset.stat.split(',').map(Number);if (delta>0?statPoints()>0&&state.stats[i]<50:state.stats[i]>state.savedStats[i])state.stats[i]+=delta;render();$(`[data-stat="${b.dataset.stat}"]`)?.focus({preventScroll:true});}
  if (b.dataset.journal) {state.journal=b.dataset.journal;render();}
  if (b.dataset.questPage) {state.questPage=Number(b.dataset.questPage);render();}
  if (b.dataset.quest !== undefined) {const i=Number(b.dataset.quest);state.accepted[i]=!state.accepted[i];render();}
  if (b.dataset.claim) {state.claimed.push(b.dataset.claim);render();$('#status').textContent='XP claim preview complete. No game data changed.';}
  if (b.dataset.city) cityModal(b.dataset.city);
  if (b.dataset.modalResult) {$('#modal').close();$('#status').textContent=b.dataset.modalResult;}
  if (b.dataset.step !== undefined && captureIdentity()) {state.creationStep=Number(b.dataset.step);render();}
  if (b.dataset.class) {state.primary=b.dataset.class;if ([state.primary,'NOBLE','BARD'].includes(state.secondary))state.secondary=state.primary==='MINER'?'WARRIOR':'MINER';render();}
  if (b.dataset.zone !== undefined) {state.zone=Number(b.dataset.zone);render();}
  switch (b.dataset.action) {
    case 'invest': changeSkill(1); break;
    case 'refund': changeSkill(-1); break;
    case 'reopen': state.closed=false;render();break;
    case 'activate': if(pending()){$('#status').textContent='Save pending points before switching specialization.';}else{state.activeSpec=state.spec;render();$('#status').textContent='Demo specialization activated. Native cooldown remains server controlled.';}break;
    case 'create': showModal('Your story begins',`<p>${esc(state.name)} · ${state.height} cm · ${zones[state.zone]}</p><p>This completes the visual creation preview. No Minecraft character was created.</p><button data-modal-result="Creation preview complete.">Return to preview</button>`);break;
    case 'warrior-mode':showModal('Warrior starting profile','<p>Melee: STR 11 · AGI 3 · VIT 5 · WIT 3</p><p>Ranged: STR 3 · AGI 11 · VIT 5 · WIT 3</p><p>Native creation retains the melee/ranged choice. These figures come from Profession.java.</p>');break;
  }
});
$('#workspace').addEventListener('contextmenu', event => {const node=event.target.closest('[data-node]');if(!node)return;event.preventDefault();state.selected=node.dataset.node.split(',').map(Number);changeSkill(-1);});
$('#workspace').addEventListener('pointerover',event=>{const node=event.target.closest('[data-node]');if(node&&!node.contains(event.relatedTarget))inspectNode(node);});
$('#workspace').addEventListener('focusin',event=>{const node=event.target.closest('[data-node]');if(node)inspectNode(node);});
$('#workspace').addEventListener('wheel',event=>{const node=event.target.closest('[data-node]');if(!node||!event.deltaY)return;event.preventDefault();state.selected=node.dataset.node.split(',').map(Number);changeSkill(event.deltaY<0?1:-1);},{passive:false});
$('#workspace').addEventListener('change', event => {if(event.target.id==='second-class')state.secondary=event.target.value;});
$('#language').addEventListener('click',()=>{state.lang=state.lang==='en'?'bg':'en';render();});
$('#creation-toggle').addEventListener('click',()=>{state.page=state.page==='creation'?'skills':'creation';state.closed=false;render();});
$('#reset').addEventListener('click',()=>{Object.assign(state,structuredClone(original));render();});
$('#close').addEventListener('click',closeDossier);$('#save').addEventListener('click',closeDossier);
document.addEventListener('keydown',event=>{if($('#modal').open||event.target.matches('input,select,textarea'))return;if(event.key.toLowerCase()==='k'||event.key==='Escape'){event.preventDefault();if(state.closed){state.closed=false;render();}else closeDossier();}});
matchMedia('(max-width:480px)').addEventListener('change',()=>{if(state.page==='skills'&&!state.closed)renderSkills();});
render();
