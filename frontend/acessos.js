const el = id => document.getElementById(id);
const estado = (msg, tipo = 'info') => { el('estado').textContent = msg; el('estado').dataset.state = tipo; };
const form = el('form'), campos = form.elements, lista = el('conta');
let auth, sdk, contas, usuarioAtivo;
async function api(rota, method='GET', body) {
    const usuario = auth?.currentUser || usuarioAtivo;
    if (!usuario) throw Error('Sua sessão expirou. Entre novamente para continuar.');
    const token = await usuario.getIdToken();
    const r = await window.yanesApiFetch('/api/' + rota, {method, headers:{Authorization:'Bearer '+token,'Content-Type':'application/json'},
        body:body === undefined ? undefined : JSON.stringify(body)});
    const dados = await r.json().catch(()=>null);
    if (!r.ok) throw Error(dados?.detail || dados?.message || `A API respondeu HTTP ${r.status} em ${r.url}.`);
    return dados;
}
function editar() {
    const conta = contas.find(c => c.id === lista.value);
    form.reset();
    campos.nome.value = conta?.nome || '';
    campos.email.value = conta?.email || '';
    campos.email.readOnly = Boolean(conta?.email);
    campos.email.required = !conta;
    campos.ativo.checked = conta?.ativo ?? true;
    el('convite').hidden = !conta?.email;
}
async function carregar(id='') {
    const usuarios = await api('usuarios');
    contas = usuarios;
    lista.replaceChildren(new Option('Nova conta',''), ...contas.map(c=>new Option(c.nome,c.id)));
    lista.value=id;
    editar();
}
lista.onchange=editar;
form.onsubmit=async event=>{
    event.preventDefault();
    const id = lista.value;
    const contaAtual = contas.find(c => c.id === id);
    const dados = {nome:campos.nome.value.trim(),email:campos.email.value.trim()||null,
        perfil:contaAtual?.perfil || 'ADMIN',ativo:campos.ativo.checked};
    if (contaAtual?.perfil === 'PROFESSOR' && contaAtual.professorId) dados.professorId = contaAtual.professorId;
    const botao=form.querySelector('button');
    botao.disabled=true;
    try {
        const conta=await api(id?'usuarios/'+encodeURIComponent(id):'usuarios',id?'PUT':'POST',dados);
        await carregar(conta.id);
        estado('Conta salva. Para o primeiro acesso, envie o link para definir senha.', 'success');
    } catch(e){estado(e.message, 'error');} finally {botao.disabled=false;}
};
el('convite').onclick=async()=>{
    const email=campos.email.value;
    if(!confirm('Enviar link de senha para '+email+'?')) return;
    try {auth.languageCode='pt-BR';await sdk.sendPasswordResetEmail(auth,email);estado('Solicitação de envio aceita.');}
    catch(e) {estado(`Não foi possível enviar o link agora. ${e.message}`, 'error');}
};
try{
    const base='https://www.gstatic.com/firebasejs/11.10.0/';
    const [{initializeApp},mod,response]=await Promise.all([import(base+'firebase-app.js'),import(base+'firebase-auth.js'),window.yanesApiFetch('/auth/config')]);
    if (!response.ok) throw Error(`A API respondeu HTTP ${response.status} em ${response.url}. Confira API_BASE_URL.`);
    const config=await response.json().catch(()=>{throw Error(`A API respondeu com um formato inesperado em ${response.url}. Confira API_BASE_URL.`);});
    sdk=mod;auth=sdk.getAuth(initializeApp(config));await auth.authStateReady();
    usuarioAtivo=auth.currentUser;
    if(!usuarioAtivo){location.replace('/?continuar=acessos.html');throw Error('Redirecionando para o acesso compartilhado.');}
    await carregar();
    el('painel').hidden=false;estado('');
}catch(e){estado(e.message, 'error');}

