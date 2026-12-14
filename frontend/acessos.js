const el = id => document.getElementById(id);
const estado = msg => { el('estado').textContent = msg; };
const form = el('form'), campos = form.elements, lista = el('conta');
let auth, sdk, contas;
async function api(rota, method='GET', body) {
    const token = await auth.currentUser.getIdToken();
    const r = await fetch(window.yanesApiUrl('/api/' + rota), {method, headers:{Authorization:'Bearer '+token,'Content-Type':'application/json'},
        body:body === undefined ? undefined : JSON.stringify(body)});
    const dados = await r.json().catch(()=>null);
    if (!r.ok) throw Error(dados?.detail || dados?.message || 'Não foi possível concluir a operação.');
    return dados;
}
function perfil() {
    const professor = campos.perfil.value === 'PROFESSOR';
    el('vinculo').hidden = !professor;
    campos.professorId.required = professor;
}
function editar() {
    const conta = contas.find(c => c.id === lista.value);
    form.reset();
    campos.nome.value = conta?.nome || '';
    campos.email.value = conta?.email || '';
    campos.email.readOnly = Boolean(conta?.email);
    campos.email.required = !conta;
    campos.perfil.value = conta?.perfil || 'CONSULTA';
    campos.professorId.value = conta?.professorId || '';
    campos.ativo.checked = conta?.ativo ?? true;
    el('convite').hidden = !conta?.email;
    perfil();
}
async function carregar(id='') {
    const [usuarios, professores] = await Promise.all([api('usuarios'),api('professores')]);
    contas = usuarios;
    lista.replaceChildren(new Option('Nova conta',''), ...contas.map(c=>new Option(c.nome+' · '+c.perfil,c.id)));
    campos.professorId.replaceChildren(new Option('Selecione',''), ...professores.map(p=>new Option(p.nome,p.id)));
    lista.value=id;
    editar();
}
lista.onchange=editar;
campos.perfil.onchange=perfil;
form.onsubmit=async event=>{
    event.preventDefault();
    const id = lista.value;
    const dados = {nome:campos.nome.value.trim(),email:campos.email.value.trim()||null,perfil:campos.perfil.value,ativo:campos.ativo.checked,
        professorId:campos.perfil.value==='PROFESSOR'?campos.professorId.value:null};
    if (dados.ativo && dados.perfil!=='CONSULTA' && !confirm('Salvar '+dados.nome+' com acesso administrativo a cadastros, contas e permissões?')) return;
    const botao=form.querySelector('button');
    botao.disabled=true;
    try {
        const conta=await api(id?'usuarios/'+encodeURIComponent(id):'usuarios',id?'PUT':'POST',dados);
        await carregar(conta.id);
        estado('Conta salva. Para o primeiro acesso, envie o link para definir senha.');
    } catch(e){estado(e.message);} finally {botao.disabled=false;}
};
el('convite').onclick=async()=>{
    const email=campos.email.value;
    if(!confirm('Enviar link de senha para '+email+'?')) return;
    try {auth.languageCode='pt-BR';await sdk.sendPasswordResetEmail(auth,email);estado('Solicitação de envio aceita.');}
    catch {estado('Não foi possível enviar o link agora.');}
};
try{
    const base='https://www.gstatic.com/firebasejs/11.10.0/';
    const [{initializeApp},mod,config]=await Promise.all([import(base+'firebase-app.js'),import(base+'firebase-auth.js'),fetch(window.yanesApiUrl('/auth/config')).then(r=>r.json())]);
    sdk=mod;auth=sdk.getAuth(initializeApp(config));await auth.authStateReady();
    if(!auth.currentUser) throw Error('Entre pelo painel administrativo ou pelo portal do professor para gerenciar contas.');
    await carregar();
    el('painel').hidden=false;estado('');
}catch(e){estado(e.message);}

