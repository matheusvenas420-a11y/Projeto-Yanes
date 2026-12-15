'use strict';
const el=id=>document.getElementById(id), make=t=>document.createElement(t);
const names={'inventario-beacons':'Beacons',blocos:'Blocos',salas:'Salas',cursos:'Cursos',turnos:'Turnos',turmas:'Turmas',disciplinas:'Matérias',professores:'Professores',aulas:'Aulas'};
const fields={'inventario-beacons':'identificadorBLE bloco andar',blocos:'codigo nome andares',salas:'codigo nome bloco andar capacidade descricao identificadorBLE',cursos:'codigo nome',turnos:'nome horarioInicio horarioFim',turmas:'codigo nome cursoId turnoId semestre',disciplinas:'codigo nome cursoId',professores:'matricula nome',aulas:'turmaId data inicio fim disciplinaId professorId salaId'};
const refs={cursoId:'cursos',turnoId:'turnos',turmaId:'turmas',disciplinaId:'disciplinas',professorId:'professores',salaId:'salas'};
const labels={codigo:'Código',nome:'Nome',temAndares:'Tem andares acima do térreo?',quantidadeAndares:'Quantos?',bloco:'Bloco',andar:'Andar',capacidade:'Capacidade',descricao:'Descrição',identificadorBLE:'Identificador BLE',cursoId:'Curso',turnoId:'Turno',semestre:'Semestre',matricula:'Matrícula',turmaId:'Turma',data:'Dia da aula',inicio:'Início',fim:'Fim',disciplinaId:'Matéria',professorId:'Professor',salaId:'Sala',horarioInicio:'Início do turno',horarioFim:'Fim do turno'};
let db={}, auth, usuarioAtivo;
async function tokenApi() {
    const usuario = auth?.currentUser || usuarioAtivo;
    if (!usuario) throw Error('Sua sessão expirou. Entre novamente para continuar.');
    return usuario.getIdToken();
}

const type=()=>el('tipo').value, opt=(s,v,t)=>s.add(new Option(t,v)), find=(c,id)=>db[c]?.find(r=>r.id===id)||{};
const local=d=>new Date(d.getTime()-d.getTimezoneOffset()*60000).toISOString(), date=d=>local(d).slice(0,10);
async function api(route,method='GET',body){const r=await window.yanesApiFetch('/api/'+route,{method,headers:{Authorization:'Bearer '+await tokenApi(),'Content-Type':'application/json'},body:JSON.stringify(body)});if(r.status===204)return;const x=await r.json().catch(()=>null);if(!r.ok)throw Error(x?.detail||x?.message||`A API respondeu HTTP ${r.status} em ${r.url}.`);if(x===null)throw Error(`A API respondeu sem JSON em ${r.url}.`);return x}
function report(e){const msg=el('msg');msg.textContent=e?.message||String(e);msg.dataset.state='error'}
let modeloFirmwareBeacon;
async function baixarFirmwareBeacon(beacon){
    const identificador=String(beacon?.identificadorBLE||'');
    if(!identificador.trim()||new TextEncoder().encode(identificador).length>26||/[\u0000-\u001f\u007f]/.test(identificador))throw Error('Use um identificador BLE com até 26 bytes UTF-8 para gerar o sketch ESP32.');
    if(!modeloFirmwareBeacon){
        modeloFirmwareBeacon=fetch('YanesBeacon.ino').then(async resposta=>{
            if(!resposta.ok)throw Error(`Não foi possível carregar o modelo do firmware (HTTP ${resposta.status}).`);
            return resposta.text();
        }).catch(erro=>{modeloFirmwareBeacon=null;throw erro;});
    }
    const modelo=await modeloFirmwareBeacon;
    const linhas=[...modelo.matchAll(/^constexpr char IDENTIFICADOR\[\] = "([^"]+)";(?=\r?$)/gm)];
    if(linhas.length!==1)throw Error('O modelo do firmware precisa conter exatamente uma declaração IDENTIFICADOR.');
    const linha=linhas[0], inicio=linha.index+linha[0].indexOf(linha[1]);
    const literalCpp=identificador.replace(/\\/g,'\\\\').replace(/"/g,'\\"');
    const sketch=modelo.slice(0,inicio)+literalCpp+modelo.slice(inicio+linha[1].length);
    const nome='Beacon_'+identificador.replace(/[^A-Za-z0-9_]/g,'_')+'.ino';
    const url=URL.createObjectURL(new Blob([sketch],{type:'text/plain;charset=utf-8'}));
    const link=document.createElement('a');link.href=url;link.download=nome;link.hidden=true;
    document.body.append(link);link.click();link.remove();setTimeout(()=>URL.revokeObjectURL(url),1000);
}
function botaoFirmwareBeacon(beacon){
    const botao=make('button');botao.type='button';botao.className='secundario';botao.textContent='Baixar firmware .ino';
    botao.setAttribute('aria-label','Baixar firmware para '+beacon.identificadorBLE);
    botao.onclick=async()=>{
        botao.disabled=true;
        try{await baixarFirmwareBeacon(beacon);el('msg').textContent='Download iniciado. Abra o .ino no Arduino IDE, compile e grave o sketch; o download não conecta nem grava o ESP32.';el('msg').dataset.state='success';}
        catch(erro){report(erro);}
        finally{botao.disabled=false;}
    };
    return botao;
}
const paginas = {
    consulta: {titulo: 'Consultar cadastros', tipos: [], dados: Object.keys(names)},
    campus: {titulo: 'Campus', tipos: ['blocos', 'salas', 'inventario-beacons'], dados: ['blocos', 'salas', 'inventario-beacons']},
    academico: {titulo: 'Acadêmico', tipos: ['cursos', 'turnos', 'turmas', 'disciplinas', 'professores']},
    grade: {titulo: 'Grade horária', tipos: ['aulas'], dados: Object.keys(names).filter(k => k !== 'inventario-beacons')}
};
let pagina, secao;
let versaoNavegacao = 0;
const links = document.querySelectorAll('nav a');
function selecionarPagina() {
    const rota = new URLSearchParams(location.search).get('pagina');
    pagina = Object.hasOwn(paginas, rota) ? rota : 'campus';
    secao = paginas[pagina];
    document.title = secao.titulo + ' · Sala certa!';
    el('titulo').textContent = secao.titulo;
    for (const link of links) {
        if (link.search === '?pagina=' + pagina) link.setAttribute('aria-current', 'page');
        else link.removeAttribute('aria-current');
    }
    el('subtitulo').textContent = pagina === 'grade' ? 'Montar aula' : 'Cadastros';
    el('tipo').hidden = secao.tipos.length === 1;
    el('tipo').replaceChildren();
    for (const k of secao.tipos) opt(el('tipo'), k, names[k]);
}
selecionarPagina();

async function load(atualizar = true) {
    const versao = versaoNavegacao;
    const keys = (secao.dados || secao.tipos).filter(k => atualizar || !Object.hasOwn(db, k));
    const dados = await Promise.all(keys.map(async k => [k, await api(k)]));
    if (versao !== versaoNavegacao) return;
    Object.assign(db, Object.fromEntries(dados));
    if (pagina === 'consulta') consultarCadastros();
    else {
        const params = new URLSearchParams(location.search);
        if (secao.tipos.includes(params.get('tipo'))) el('tipo').value = params.get('tipo');
        records(atualizar ? '' : params.get('registro'));
        if (pagina === 'grade') filters();
    }
}

function mostrarCadastros(mostrar) {
    const secao = el('cadastros');
    if (secao) secao.hidden = !mostrar;
    else for (const id of ['subtitulo', 'registro', 'editor']) el(id).hidden = !mostrar;
}

async function navegar() {
    const versao = ++versaoNavegacao;
    selecionarPagina();
    mostrarCadastros(false);
    el('calendario').hidden = true;
    if (el('consulta')) el('consulta').hidden = true;
    el('msg').textContent = 'Carregando…';
    try {
        await load(pagina === 'consulta');
        if (versao !== versaoNavegacao) return;
        mostrarCadastros(pagina !== 'consulta');
        if (el('consulta')) el('consulta').hidden = pagina !== 'consulta';
        el('calendario').hidden = pagina !== 'grade';
        el('msg').textContent = '';
    } catch (erro) {
        if (versao === versaoNavegacao) report(erro);
    }
}
for (const link of links) link.addEventListener('click', event => {
    if (event.button !== 0 || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
    event.preventDefault();
    if (link.search !== location.search) history.pushState(null, '', link.href);
    navegar();
});
window.addEventListener('popstate', () => { if (auth?.currentUser) navegar(); });
async function firebase() {
    const sdk = await import('https://www.gstatic.com/firebasejs/11.10.0/firebase-auth.js');
    if (!auth) {
        const { initializeApp } = await import('https://www.gstatic.com/firebasejs/11.10.0/firebase-app.js');
        const response = await window.yanesApiFetch('/auth/config');
        if (!response.ok) throw Error(`A API respondeu HTTP ${response.status} em ${response.url}. Confira API_BASE_URL.`);
        const config = await response.json().catch(() => { throw Error(`A API respondeu com um formato inesperado em ${response.url}. Confira API_BASE_URL.`); });
        if (!config.apiKey) throw Error('Configure FIREBASE_WEB_API_KEY no servidor para habilitar o login.');
        auth = sdk.getAuth(initializeApp(config));
        await sdk.setPersistence(auth, sdk.browserSessionPersistence);
    }
    return sdk;
}
function mostrarPainel() {
    el('login').reset();
    el('login').hidden = true;
    el('painel').hidden = false;
    mostrarCadastros(pagina !== 'consulta');
    if (el('consulta')) el('consulta').hidden = pagina !== 'consulta';
    el('calendario').hidden = pagina !== 'grade';
    el('msg').textContent = '';
}
el('recuperar').onclick = async event => {
    const email = el('login').elements.email;
    email.value = email.value.trim();
    if (!email.reportValidity()) { email.focus(); return; }
    const button = event.currentTarget;
    button.disabled = true;
    el('msg').textContent = 'Solicitando o link de recuperação…';
    try {
        const sdk = await firebase();
        auth.languageCode = 'pt-BR';
        await sdk.sendPasswordResetEmail(auth, email.value);
    } catch (err) {
        if (err.code !== 'auth/user-not-found') {
            el('msg').textContent = err.code === 'auth/too-many-requests'
                ? 'Muitas tentativas. Aguarde um pouco antes de tentar novamente.'
                : 'Não foi possível solicitar o link. Confira sua conexão e tente novamente.';
            return;
        }
    } finally { button.disabled = false; }
        el('msg').dataset.state = 'info';
        el('msg').textContent = 'Se houver uma conta com esse e-mail, você receberá um link para criar outra senha. Confira também a pasta de spam.';
};
el('login').onsubmit = async event => {
    event.preventDefault();
    const form = event.currentTarget, button = form.querySelector('button');
    button.disabled = true;
    try {
        const sdk = await firebase();
        const credencial = await sdk.signInWithEmailAndPassword(auth, form.elements.email.value.trim(), form.elements.senha.value);
        usuarioAtivo = credencial.user;
        const continuar = new URLSearchParams(location.search).get('continuar');
        if (continuar === 'professor.html' || continuar === 'acessos.html') {
            location.assign(continuar);
            return;
        }
        await load(false);
        mostrarPainel();
    } catch (err) {
        if (auth) await auth.signOut();
        usuarioAtivo = null;
        form.elements.senha.value = '';
        report(err.code === 'auth/network-request-failed'
            ? Error(`Não foi possível conectar ao Firebase Authentication. Confira sua conexão. Detalhe: ${err.message}`)
            : err.code ? Error('Não foi possível entrar. Confira a conta e a senha.') : err);
    } finally { button.disabled = false; }
};
el('sair').onclick = async () => { await auth.signOut(); usuarioAtivo = null; location.reload(); };
async function restaurar() {
    el('login').querySelector('button').disabled = true;
    try {
        await firebase();
        await auth.authStateReady();
        usuarioAtivo = auth.currentUser;
        if (usuarioAtivo) { await load(false); mostrarPainel(); }
    } catch (err) { report(err); }
    finally { el('login').querySelector('button').disabled = false; if (el('painel').hidden) el('login').hidden = false; }
}
function estadoBeacon(b) {
    if (b.salaId) return 'Associado a ' + (find('salas', b.salaId).nome || b.salaId);
    return b.ativo ? 'Livre' : 'Inativo';
}
function atualizarBeacons(form, salaId, selecionado) {
    const campo = form.elements.identificadorBLE;
    if (type() !== 'salas' || !campo) return;
    campo.replaceChildren();
    opt(campo, '', 'Sem beacon');
    const bloco = form.elements.bloco.value, andar = form.elements.andar.value;
    for (const b of db['inventario-beacons']) {
        const sala = find('salas', b.salaId);
        if (!b.ativo || (b.salaId && b.salaId !== salaId) || andar === ''
                || (b.bloco ?? sala.bloco) !== bloco || String(b.andar ?? sala.andar) !== andar) continue;
        opt(campo, b.identificadorBLE, b.identificadorBLE + ' · ' + estadoBeacon(b));
    }
    campo.value = selecionado || '';
    if (campo.selectedIndex < 0) campo.value = '';
    campo.parentElement.firstChild.textContent = 'Beacon';
}
function title(r){if(r.identificadorBLE)return r.identificadorBLE+' · '+estadoBeacon(r);return r.nome||[new Date(r.inicio).toLocaleString('pt-BR'),find('turmas',r.turmaId).nome].join(' · ')}
function records(id){const s=el('registro');s.replaceChildren();opt(s,'','Novo registro');for(const r of db[type()].filter(r=>r.status!=='CANCELADA'))opt(s,r.id,title(r));if(typeof id==='string'&&[...s.options].some(o=>o.value===id))s.value=id;editor();const beacon=el('editor').elements.identificadorBLE;if(type()==='inventario-beacons'&&beacon){beacon.maxLength=64;beacon.title='Use YANES- seguido de letras maiúsculas, números, : _ ou - (até 64 caracteres).';}}
function control(parent,key,choices,value,all=false){const l=make('label');l.textContent=labels[key]||key;const c=make(choices?'select':'input');c.name=key;if(choices){opt(c,'',all?'Todos':'Selecione');for(const [v,t] of choices)opt(c,v,t)}else if(['inicio','fim','horarioInicio','horarioFim'].includes(key))c.type='time';else if(key==='data')c.type='date';else if(['semestre','capacidade'].includes(key))c.type='number';c.value=value??'';l.append(c);parent.append(l);return c}
const choices=k=>db[k].filter(r=>r.ativo!==false).map(r=>[r.id,r.nome]);
const rotuloAndar = n => Number(n) === 0 ? 'Térreo' : n + 'º andar';
const andaresDoBloco = codigo => [...(db.blocos.find(b => b.codigo === codigo)?.andares || [])].sort((a,b) => a-b);
const apenasTerreo = andares => andares.length === 1 && Number(andares[0]) === 0;
function editarAndares(form, andares = []) {
    const total = Math.max(0, ...andares);
    const tem = control(form, 'temAndares', [['nao', 'Não'], ['sim', 'Sim']], total > 0 ? 'sim' : 'nao');
    const quantidade = control(form, 'quantidadeAndares', null, total || '');
    quantidade.type = 'number';
    quantidade.min = '1';
    quantidade.max = String(Math.max(1000, total));
    quantidade.step = '1';
    const atualizar = () => {
        const mostrar = tem.value === 'sim';
        quantidade.parentElement.hidden = !mostrar;
        quantidade.disabled = !mostrar;
        quantidade.required = mostrar;
    };
    tem.onchange = atualizar;
    atualizar();
}
function editor(){const f=el('editor'),k=type(),id=el('registro').value,r=find(k,id);f.replaceChildren();for(const key of fields[k].split(' ')){if(key==='andares'){editarAndares(f,r.andares);continue}let v=r[key]??(k==='inventario-beacons'&&r.salaId?find('salas',r.salaId)[key]:undefined),list=refs[key]?choices(refs[key]):null;if(key==='bloco')list=db.blocos.map(b=>[b.codigo,b.nome]);if(key==='andar'){const andares=andaresDoBloco(f.elements.bloco.value);list=andares.map(n=>[n,rotuloAndar(n)]);if(apenasTerreo(andares))v=0;}if(key==='disciplinaId')list=choices('disciplinas').filter(([id])=>find('disciplinas',id).cursoId===find('turmas',f.elements.turmaId.value).cursoId);if(k==='turnos'&&key==='nome')list=[...new Set(['Matutino','Vespertino','Noturno',...(v?[v]:[])])].map(n=>[n,n]);if(key==='identificadorBLE'&&k==='salas')list=[];if(k==='aulas'&&r.inicio){if(key==='data')v=date(new Date(r.inicio));if(['inicio','fim'].includes(key))v=local(new Date(r[key])).slice(11,16)}const c=control(f,key,list,v);c.required=!['descricao','capacidade'].includes(key)&&!(k==='salas'&&key==='identificadorBLE');if(key==='identificadorBLE'){c.maxLength=26;c.title='Máximo de 26 bytes UTF-8 para caber no anúncio BLE.';const ajuda=make('small');ajuda.textContent='Máximo de 26 bytes UTF-8 (limite do anúncio BLE).';c.parentElement.append(ajuda);const validar=()=>c.setCustomValidity(new TextEncoder().encode(c.value).length>26?'Use no máximo 26 bytes UTF-8.':'');c.addEventListener('input',validar);validar();}if(k==='salas'&&key==='andar')c.onchange=()=>atualizarBeacons(f,id,f.elements.identificadorBLE.value);if(key==='bloco'||key==='turmaId')c.onchange=()=>{const dest=f.elements[key==='bloco'?'andar':'disciplinaId'];dest.replaceChildren();opt(dest,'','Selecione');if(key==='bloco'){const andares=andaresDoBloco(c.value);for(const n of andares)opt(dest,n,rotuloAndar(n));if(apenasTerreo(andares))dest.value='0';atualizarBeacons(f,id,f.elements.identificadorBLE?.value);}else for(const d of db.disciplinas.filter(d=>d.ativo&&d.cursoId===find('turmas',c.value).cursoId))opt(dest,d.id,d.nome)}}if(k==='salas')atualizarBeacons(f,id,db['inventario-beacons'].find(b=>b.ativo&&b.salaId===id)?.identificadorBLE);if(k==='inventario-beacons'&&id){f.elements.identificadorBLE.readOnly=true;const estado=make('p');estado.textContent=estadoBeacon(r);f.append(estado);}const b=make('button');b.textContent='Salvar';f.append(b);if(id)f.append(botaoExcluir(k,r));}
el('tipo').onchange=records;el('registro').onchange=editor;
el('editor').onsubmit=async e=>{e.preventDefault();const f=e.target,d=Object.fromEntries(new FormData(f)),k=type(),id=el('registro').value;try{if(k==='blocos'){const anteriores=find(k,id).andares||[];const total=d.temAndares==='sim'?Number(d.quantidadeAndares):0;d.andares=[...anteriores.filter(n=>n<0),...Array.from({length:total+1},(_,n)=>n)];delete d.temAndares;delete d.quantidadeAndares}for(const p of ['semestre','andar','capacidade'])if(p in d)d[p]=d[p]===''?null:Number(d[p]);if(k==='aulas'){for(const p of ['inicio','fim'])d[p]=new Date(d.data+'T'+d[p]).toISOString();if(d.inicio>=d.fim)throw Error('O fim deve ser posterior ao início.');el('semana').value=d.data;delete d.data}f.querySelector('button').disabled=true;await api(k+(id?'/'+encodeURIComponent(id):''),id?'PUT':'POST',d);await load();el('msg').textContent='Registro salvo.';el('msg').dataset.state='success'}catch(err){report(err)}finally{f.querySelector('button').disabled=false}};
function filters(){const box=el('filtros'),prev=Object.fromEntries([...box.querySelectorAll('select')].map(s=>[s.name,s.value]));box.replaceChildren();for(const k of ['cursoId','turmaId','turnoId','professorId','bloco','salaId'])control(box,k,k==='bloco'?db.blocos.map(b=>[b.codigo,b.nome]):choices(refs[k]),prev[k],true).onchange=render;render()}
el('semana').value=date(new Date());el('semana').onchange=render;
function render(){const grid=el('grade');grid.replaceChildren();if(!el('semana').value)return;const day=new Date(el('semana').value+'T12:00');day.setDate(day.getDate()-(day.getDay()+6)%7);for(let i=0;i<7;i++,day.setDate(day.getDate()+1)){const col=make('article'),h=make('strong');h.textContent=day.toLocaleDateString('pt-BR',{weekday:'short',day:'numeric',month:'numeric'});col.append(h);for(const a of db.aulas){const t=find('turmas',a.turmaId),s=find('salas',a.salaId),row={...a,cursoId:t.cursoId,turnoId:t.turnoId,bloco:s.bloco};if(a.status==='CANCELADA'||date(new Date(a.inicio))!==date(day)||[...el('filtros').querySelectorAll('select')].some(f=>f.value&&row[f.name]!==f.value))continue;const p=make('p');p.textContent=[local(new Date(a.inicio)).slice(11,16)+'–'+local(new Date(a.fim)).slice(11,16),find('disciplinas',a.disciplinaId).nome,t.nome,find('professores',a.professorId).nome,s.nome].join('\n');col.append(p,botaoExcluir('aulas',a,find('disciplinas',a.disciplinaId).nome+' · '+dataAula(a.inicio)))}grid.append(col)}}


const categorias = {...names, andares:'Andares'};
const texto = value => String(value ?? '').normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase();
const nomeRegistro = (tipo, id) => find(tipo,id).nome || id || '—';
const dataAula = value => value ? new Date(value).toLocaleString('pt-BR') : '—';
function dadosConsulta(tipo, r) {
    const sala = tipo==='salas' ? r : find('salas',r.salaId);
    const bloco = r.bloco ?? sala.bloco ?? (tipo==='blocos'?r.codigo:null);
    const andar = r.andar ?? sala.andar;
    const turma = tipo==='turmas'?r:find('turmas',r.turmaId);
    const local = db.blocos?.find(b=>b.codigo===bloco)?.nome || bloco;
    const campos = {};
    if(r.codigo) campos.Código=r.codigo;
    if(r.matricula) campos.Matrícula=r.matricula;
    if(local) campos.Bloco=local;
    if(andar!=null) campos.Andar=rotuloAndar(andar);
    if(r.andares) campos.Andares=r.andares.map(rotuloAndar).join(', ');
    if(tipo==='andares') campos.Salas=db.salas.filter(s=>s.bloco===bloco&&s.andar===andar).map(s=>s.nome).join(', ')||'—';
    if(tipo==='salas') {
        campos.Beacon=db['inventario-beacons'].find(b=>b.salaId===r.id&&b.ativo)?.identificadorBLE||'Sem beacon';
        campos.Capacidade=r.capacidade;
    }
    if(r.salaId) campos.Sala=nomeRegistro('salas',r.salaId);
    if(r.cursoId||turma.cursoId) campos.Curso=nomeRegistro('cursos',r.cursoId||turma.cursoId);
    if(turma.turnoId) campos.Turno=nomeRegistro('turnos',turma.turnoId);
    if(r.horarioInicio) campos.Horário=r.horarioInicio+'–'+r.horarioFim;
    if(r.semestre) campos.Semestre=r.semestre;
    if(r.turmaId) campos.Turma=nomeRegistro('turmas',r.turmaId);
    if(r.disciplinaId) campos.Matéria=nomeRegistro('disciplinas',r.disciplinaId);
    if(r.professorId) campos.Professor=nomeRegistro('professores',r.professorId);
    if(r.inicio) {campos.Início=dataAula(r.inicio);campos.Fim=dataAula(r.fim);}
    if(r.descricao) campos.Descrição=r.descricao;
    campos.Situação=tipo==='inventario-beacons'?estadoBeacon(r):r.status||(r.ativo===false?'Inativo':'Ativo');
    return {bloco,campos};
}
function botaoExcluir(tipo, registro, titulo = title(registro)) {
    const botao = make('button');
    botao.type = 'button';
    botao.className = 'excluir';
    botao.textContent = 'Excluir';
    botao.onclick = async () => {
        const rota = tipo + '/' + encodeURIComponent(registro.id);
        const paginaInicial = pagina;
        botao.disabled = true;
        try {
            const impacto = await api(rota + '/impacto-exclusao');
            if (impacto.bloqueios.length) {
                report(Error('Não foi possível excluir ' + titulo + '. ' + [...impacto.bloqueios,...impacto.efeitos].join(' ')));
                return;
            }
            if (!confirm(['Excluir definitivamente ' + titulo + '?', ...impacto.efeitos].join('\n\n'))) return;
            const consulta = new URLSearchParams();
            consulta.set('efeitosConfirmados', impacto.efeitos.join('\n'));
            await api(rota + '?' + consulta, 'DELETE');
            db = {};
            await load();
            if (paginaInicial === pagina) { el('msg').textContent = 'Registro excluído.'; el('msg').dataset.state = 'success'; }
        } catch (erro) { report(erro); }
        finally { botao.disabled = false; }
    };
    return botao;
}

function consultarCadastros() {
    const tipo=el('categoria').value;
    const registros=tipo==='andares'?db.blocos.flatMap(b=>(b.andares||[]).map(andar=>({id:b.id,bloco:b.codigo,andar,nome:rotuloAndar(andar)}))):db[tipo]||[];
    const itens=registros.map(r=>({r,...dadosConsulta(tipo,r)}));
    const preencher=(id, opcoes)=> {
        const select=el(id), anterior=select.value;
        select.replaceChildren();
        opt(select,'','Todos');
        for(const [v,t] of opcoes) opt(select,v,t);
        select.value=opcoes.some(([v])=>v===anterior)?anterior:'';
    };
    preencher('local-consulta',[...new Map(itens.filter(i=>i.bloco).map(i=>[i.bloco,i.campos.Bloco]))]);
    preencher('situacao-consulta',[...new Set(itens.map(i=>i.campos.Situação))].map(s=>[s,s]));
    const busca=texto(el('busca').value.trim());
    const lista=el('resultado-consulta');
    lista.replaceChildren();
    for(const {r,bloco,campos} of itens){
        const titulo=r.nome||r.identificadorBLE||campos.Matéria||r.id;
        if(!texto([titulo,...Object.values(campos)].join(' ')).includes(busca)) continue;
        if(el('local-consulta').value&&el('local-consulta').value!==bloco) continue;
        if(el('situacao-consulta').value&&el('situacao-consulta').value!==campos.Situação) continue;
        const detalhe=make('details'), resumo=make('summary'), dados=make('dl');
        resumo.textContent=titulo+' · '+campos.Situação;
        detalhe.append(resumo,dados);
        for(const [nome,valor] of Object.entries(campos)){
            if(valor==null)continue;
            const dt=make('dt'),dd=make('dd');dt.textContent=nome;dd.textContent=valor;dados.append(dt,dd);
        }
        const cadastro=tipo==='andares'?'blocos':tipo;
        const destino=cadastro==='aulas'?'grade':paginas.campus.tipos.includes(cadastro)?'campus':'academico';
        if(r.status!=='CANCELADA'){
            const link=make('a');link.textContent=tipo==='andares'?'Editar bloco':'Editar';
            link.href='?'+new URLSearchParams({pagina:destino,tipo:cadastro,registro:r.id});
            link.onclick=event=>{
                if(event.ctrlKey||event.metaKey||event.shiftKey||event.altKey)return;
                event.preventDefault();history.pushState(null,'',link.href);navegar();
            };
            detalhe.append(link);
        }
        if(tipo==='inventario-beacons') detalhe.append(botaoFirmwareBeacon(r));
        if(tipo!=='andares'){
            detalhe.append(botaoExcluir(tipo,r,titulo));
        }
        lista.append(detalhe);
    }
    if(!lista.children.length)lista.textContent='Nenhum cadastro encontrado.';
}
if(el('consulta')){
    for(const [tipo,nome] of Object.entries(categorias))opt(el('categoria'),tipo,nome);
    el('busca').oninput=consultarCadastros;
    for(const id of ['categoria','local-consulta','situacao-consulta'])el(id).onchange=consultarCadastros;
    el('limpar-consulta').onclick=()=>{el('busca').value='';el('local-consulta').value='';el('situacao-consulta').value='';consultarCadastros();};
}
restaurar();










