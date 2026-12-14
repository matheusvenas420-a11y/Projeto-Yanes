window.YANES_API_BASE_URL = '';
window.yanesApiUrl = path => {
    const base = window.YANES_API_BASE_URL || window.location.origin;
    return `${base.replace(/\/+$/, '')}/${path.replace(/^\/+/, '')}`;
};
