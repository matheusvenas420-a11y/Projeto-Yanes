const el = id => document.getElementById(id);
const form = el('aula');
const campos = form.elements;
let auth, sdk, catalogos, aulas = [], editando = null;
const selecionadas = new Set();
const zona = 'America/Sao_Paulo';
const aviso = mensagem => { el('estado').textContent = mensagem; };
const achar = (tipo, id) => catalogos[tipo].find(r => r.id === id);
const nome = (tipo, id) => achar(tipo, id)?.nome || '—';
const ativos = tipo => catalogos[tipo].filter(r => r.ativo !== false);
const opcoes = itens => itens.map(r => [r.id,r.nome]);
const andarLabel = n => Number(n) === 0 ? 'Térreo' : n + 'º andar';
const partes = valor => {
    const dt = new Intl.DateTimeFormat('sv-SE', {timeZone:zona,dateStyle:'short',timeStyle:'short'}).format(new Date(valor));
    return dt.split(' ');
};

async function api(rota, metodo = 'GET', corpo) {
    const token = await auth.currentUser.getIdToken();
    const resposta = await fetch(window.yanesApiUrl('/api/portal-professor/' + rota), {
        method:metodo, headers:{Authorization:'Bearer '+token,'Content-Type':'application/json'},
        body:corpo === undefined ? undefined : JSON.stringify(corpo)
    });
    const dados = resposta.status === 204 ? null : await resposta.json().catch(() => null);
    if (!resposta.ok) throw Error(dados?.detail || dados?.message || 'O portal não conseguiu concluir a solicitação.');
    return dados;
}
function preencher(campo, itens, inicial = 'Selecione') {
    const valor = campo.value;
    campo.replaceChildren(new Option(inicial,''));
    for (const [id,rotulo] of itens) campo.add(new Option(rotulo,id));
    if ([...campo.options].some(o => o.value === valor)) campo.value = valor;
}

function atualizarCurso() {
    preencher(campos.turmaId, opcoes(ativos('turmas').filter(t=>t.cursoId===campos.cursoId.value)));
    preencher(campos.disciplinaId, opcoes(ativos('disciplinas').filter(m=>m.cursoId===campos.cursoId.value)));
    atualizarTurno();
}
function atualizarTurno() {
    const turno = achar('turmas',campos.turmaId.value)?.turnoId;
    campos.turno.value = turno ? nome('turnos',turno) : '';
}
function atualizarBloco() {
    const bloco = ativos('blocos').find(b=>b.codigo===campos.bloco.value);
    const andares = [...(bloco?.andares || [])].sort((a,b)=>a-b);
    preencher(campos.andar, andares.map(n=>[n,andarLabel(n)]));
    if (andares.length === 1) campos.andar.value = String(andares[0]);
    atualizarSalas();
}
function atualizarSalas() {
    preencher(campos.salaId, opcoes(ativos('salas').filter(s=>s.bloco===campos.bloco.value
        && campos.andar.value !== '' && String(s.andar)===campos.andar.value)));
}
campos.cursoId.onchange=atualizarCurso;
campos.turmaId.onchange=atualizarTurno;
campos.bloco.onchange=atualizarBloco;
campos.andar.onchange=atualizarSalas;

function abrirAba(lista) {
    el('minhas').hidden=!lista;
    el('informar').hidden=lista;
    el('aba-form').setAttribute('aria-pressed',String(!lista));
    el('aba-lista').setAttribute('aria-pressed',String(lista));
}
el('aba-form').onclick=()=>abrirAba(false);
el('aba-lista').onclick=el('ver-aulas').onclick=()=>abrirAba(true);
el('nova-aula').onclick=()=>{limpar();abrirAba(false);};
el('mostrar-senha').onclick=()=>{const senha=el('senha'), visivel=senha.type==='password';senha.type=visivel?'text':'password';el('mostrar-senha').textContent=visivel?'Ocultar':'Mostrar';el('mostrar-senha').setAttribute('aria-pressed',String(visivel));};
el('data-hoje').textContent=new Intl.DateTimeFormat('pt-BR',{dateStyle:'full',timeZone:zona}).format(new Date());
function limpar() {
    form.reset();editando=null;
    campos.data.value=partes(Date.now())[0];
    atualizarCurso();atualizarBloco();
    el('titulo-form').textContent='Informar aula';
    el('cancelar-edicao').hidden=true;
}
el('cancelar-edicao').onclick=limpar;
function editar(aula) {
    const turma=achar('turmas',aula.turmaId), sala=achar('salas',aula.salaId);
    if (!turma || !sala) { aviso('Esta aula tem um cadastro indisponível. Procure a coordenação.'); return; }
    limpar();editando=aula.id;
    campos.cursoId.value=turma.cursoId;atualizarCurso();
    campos.turmaId.value=aula.turmaId;atualizarTurno();
    campos.disciplinaId.value=aula.disciplinaId;
    campos.bloco.value=sala.bloco;atualizarBloco();
    campos.andar.value=String(sala.andar);atualizarSalas();campos.salaId.value=aula.salaId;
    [campos.data.value,campos.inicio.value]=partes(aula.inicio);
    campos.fim.value=partes(aula.fim)[1];
    campos.observacao.value=aula.observacao||'';
    el('titulo-form').textContent='Editar aula';
    el('cancelar-edicao').hidden=false;
    abrirAba(false); campos.cursoId.focus();
}
const titulo = aula => nome('disciplinas',aula.disciplinaId)+' · '+nome('turmas',aula.turmaId);
function cartao(aula, controles) {
    const card=document.createElement('article'), h=document.createElement('strong'), p=document.createElement('p');
    const corpo=document.createElement('div');corpo.className='aula-corpo';card.append(corpo);
    h.textContent=titulo(aula); const [data,inicio]=partes(aula.inicio);
    const sala=achar('salas',aula.salaId);
    p.textContent=[data.split('-').reverse().join('/'),inicio+'–'+partes(aula.fim)[1],sala?.nome,
        sala?.bloco?'Bloco '+sala.bloco:null,sala?.andar!=null?andarLabel(sala.andar):null,aula.status==='CANCELADA'?'Cancelada':null].filter(Boolean).join(' · ');
    corpo.append(h,p);
    if(aula.observacao){const obs=document.createElement('p');obs.textContent=aula.observacao;corpo.append(obs);}
    if(controles){
        const acoes=document.createElement('div');acoes.className='aula-acoes';card.append(acoes);
        const label=document.createElement('label'), check=document.createElement('input');
        check.type='checkbox';check.checked=selecionadas.has(aula.id);
        check.onchange=()=>{if(check.checked)selecionadas.add(aula.id);else selecionadas.delete(aula.id);atualizarLote();};
        check.setAttribute('aria-label','Selecionar '+titulo(aula));label.append(check);label.className='selecao-aula';card.prepend(label);
        const horario=document.createElement('div'), hora=document.createElement('small');
        horario.textContent=data.split('-').reverse().join('/');hora.textContent=inicio+'–'+partes(aula.fim)[1];horario.append(hora);
        const materia=document.createElement('div'), turma=document.createElement('div'), local=document.createElement('div');
        materia.textContent=nome('disciplinas',aula.disciplinaId);turma.textContent=nome('turmas',aula.turmaId);local.textContent=sala?.nome||'—';
        if(aula.observacao){const nota=document.createElement('small');nota.textContent=aula.observacao;materia.append(nota);}
        if(aula.status==='CANCELADA'){const status=document.createElement('small');status.textContent='Cancelada';horario.append(status);}
        corpo.replaceWith(horario,materia,turma,local);
        for(const [rotulo,acao] of [['Editar',()=>editar(aula)],['Excluir',()=>excluir([aula])]]){
            if(rotulo==='Editar'&&aula.status==='CANCELADA')continue;
            const b=document.createElement('button');b.type='button';b.textContent=rotulo;b.onclick=acao;
            if(rotulo==='Excluir')b.className='excluir';acoes.append(b);
        }
    }
    return card;
}
const normalizar = s => s.normalize('NFD').replace(/\p{Diacritic}/gu,'').toLowerCase();
function filtrar(aula) {
    const periodo=el('periodo').value, turma=achar('turmas',aula.turmaId);
    const proxima=aula.status!=='CANCELADA'&&new Date(aula.fim)>new Date();
    if (periodo!=='todas'&&(periodo==='proximas')!==proxima) return false;
    for (const [f,v] of [['curso',turma?.cursoId],['turma',aula.turmaId],['turno',turma?.turnoId],['materia',aula.disciplinaId],['data',partes(aula.inicio)[0]]]) {
        if (el('filtro-'+f).value&&el('filtro-'+f).value!==v)return false;
    }
    const sala=achar('salas',aula.salaId);
    for(const [f,v] of [['bloco',sala?.bloco],['andar',sala?.andar],['sala',aula.salaId]]){
        if(el('filtro-'+f).value&&el('filtro-'+f).value!==String(v))return false;
    }
    return normalizar(titulo(aula)+' '+nome('salas',aula.salaId)).includes(normalizar(el('busca').value.trim()));
}
function atualizarLote() {
    el('excluir-lote').disabled=!selecionadas.size;
    el('excluir-lote').textContent=selecionadas.size?'Excluir selecionadas ('+selecionadas.size+')':'Excluir selecionadas';
}
function render() {
    const hoje=partes(Date.now())[0];
    const dia=aulas.filter(a=>a.status!=='CANCELADA'&&partes(a.inicio)[0]===hoje);
    el('hoje').replaceChildren(...(dia.length?dia.map(a=>cartao(a,false)):['Nenhuma aula hoje.']));
    const lista=aulas.filter(filtrar);
    if(el('periodo').value==='historico')lista.reverse();
    el('lista').replaceChildren(...(lista.length?lista.map(a=>cartao(a,true)):['Nenhuma aula encontrada.']));
    atualizarLote();
}
for (const aba of document.querySelectorAll('[data-periodo]')) {
    aba.onclick = () => {
        el('periodo').value = aba.dataset.periodo;
        for (const outra of document.querySelectorAll('[data-periodo]')) {
            outra.setAttribute('aria-pressed', String(outra === aba));
        }
        selecionadas.clear();
        render();
    };
}
for(const id of ['filtro-curso','filtro-turma','filtro-turno','filtro-materia','filtro-data','filtro-bloco','filtro-andar','filtro-sala','busca']){
    el(id).oninput=()=>{selecionadas.clear();if(catalogos)render();};
}
async function excluir(itens) {
    if(itens.length>50){aviso('Selecione até 50 aulas por vez.');return;}
    if(!confirm('Excluir definitivamente?\n\n'+itens.map(a=>titulo(a)+' · '+partes(a.inicio).join(' ')).join('\n')))return;
    try{
        await api('aulas/exclusao','POST',{ids:itens.map(a=>a.id)});
        const ids=new Set(itens.map(a=>a.id));
        aulas=aulas.filter(a=>!ids.has(a.id));selecionadas.clear();
        if(ids.has(editando))limpar();
        render();aviso('Exclusão concluída.');
    }catch(e){aviso(e.message);}
}
el('excluir-lote').onclick=()=>excluir(aulas.filter(a=>selecionadas.has(a.id)));
form.onsubmit=async event=>{
    event.preventDefault();
    const dados=new FormData(form), data=dados.get('data');
    const inicio=data+'T'+dados.get('inicio')+':00-03:00', fim=data+'T'+dados.get('fim')+':00-03:00';
    if(inicio>=fim){aviso('O término deve ser depois do início.');campos.fim.focus();return;}
    el('salvar').disabled=true;aviso('Salvando…');
    try{
        const aula=await api('aulas'+(editando?'/'+encodeURIComponent(editando):''),editando?'PUT':'POST',
            {turmaId:dados.get('turmaId'),disciplinaId:dados.get('disciplinaId'),salaId:dados.get('salaId'),inicio,fim,observacao:dados.get('observacao').trim()});
        aulas=[...aulas.filter(a=>a.id!==aula.id),aula].sort((a,b)=>a.inicio.localeCompare(b.inicio));
        limpar();render();aviso('Aula salva com sucesso.');
    }catch(e){aviso(e.message);}
    finally{el('salvar').disabled=false;}
};
async function abrirPortal(){
    aviso('Carregando suas aulas…');
    [catalogos,aulas]=await Promise.all([api('catalogos'),api('aulas')]);
    preencher(campos.cursoId,opcoes(ativos('cursos')));
    preencher(campos.bloco,ativos('blocos').map(b=>[b.codigo,b.nome]));
    for(const [id,tipo] of [['curso','cursos'],['turma','turmas'],['turno','turnos'],['materia','disciplinas']]){
        preencher(el('filtro-'+id),opcoes(catalogos[tipo]),'Todos');
    }
    preencher(el('filtro-bloco'),catalogos.blocos.map(b=>[b.codigo,b.nome]),'Todos os blocos');
    preencher(el('filtro-andar'),[...new Set(catalogos.blocos.flatMap(b=>b.andares||[]))].sort((a,b)=>a-b).map(n=>[n,andarLabel(n)]),'Todos os andares');
    preencher(el('filtro-sala'),opcoes(catalogos.salas),'Todas as salas');
    el('acesso').hidden=true;el('painel').hidden=false;
    document.body.classList.add('autenticado');
    limpar();render();aviso('');
}
const login=el('login');
login.onsubmit=async event=>{
    event.preventDefault(); const senha=login.elements.senha, botao=login.querySelector('button[type=submit]');
    botao.disabled=true;aviso('Entrando…');
    try{
        await sdk.setPersistence(auth,login.elements.lembrar.checked?sdk.browserLocalPersistence:sdk.browserSessionPersistence);
        await sdk.signInWithEmailAndPassword(auth,login.elements.email.value.trim(),senha.value);
        await abrirPortal();
    }catch(e){
        aviso(e.code?'Não foi possível entrar. Confira seu e-mail e sua senha.':e.message+' Se for seu primeiro acesso, procure a coordenação.');
        if(auth.currentUser) await sdk.signOut(auth);
    }finally{senha.value='';botao.disabled=false;}
};
el('recuperar').onclick=async()=>{
    const email=login.elements.email;if(!email.reportValidity())return;
    el('recuperar').disabled=true;
    try{auth.languageCode='pt-BR';await sdk.sendPasswordResetEmail(auth,email.value.trim());}
    catch(e){if(e.code!=='auth/user-not-found'){aviso('Não foi possível enviar o link. Tente novamente.');return;}}
    finally{el('recuperar').disabled=false;}
    aviso('Se houver uma conta com esse e-mail, você receberá um link para redefinir a senha.');
};
el('sair').onclick=async()=>{await sdk.signOut(auth);location.reload();};
try {
    const base='https://www.gstatic.com/firebasejs/11.10.0/';
    const [{initializeApp},mod,config]=await Promise.all([import(base+'firebase-app.js'),import(base+'firebase-auth.js'),fetch(window.yanesApiUrl('/auth/config')).then(r=>r.json())]);
    sdk=mod;auth=sdk.getAuth(initializeApp(config));await auth.authStateReady();
    if(auth.currentUser){
        try{await abrirPortal();}catch(e){await sdk.signOut(auth);aviso(e.message);el('acesso').hidden=false;}
    }else{el('acesso').hidden=false;aviso('');}
}catch{aviso('Não foi possível carregar a autenticação. Atualize a página para tentar novamente.');}


