window.YANES_API_BASE_URL = '';
window.yanesApiUrl = path => {
    const base = (window.YANES_API_BASE_URL || window.location.origin).trim().replace(/\/+$/, '');
    return new URL(String(path).replace(/^\/+/, ''), `${base}/`).toString();
};
window.yanesApiFetch = async (path, options) => {
    let url;
    try {
        url = window.yanesApiUrl(path);
    } catch (error) {
        throw new Error(`A URL da API é inválida. Confira API_BASE_URL. Detalhe: ${error.message}`, {cause: error});
    }
    try {
        return await fetch(url, options);
    } catch (error) {
        throw new Error(`Não foi possível conectar à API em ${url}. Verifique API_BASE_URL, se o serviço está ativo e se YANES_ORIGENS_WEB permite a origem ${window.location.origin}. Em produção, use uma URL HTTPS. Detalhe: ${error.message}`, {cause: error});
    }
};
