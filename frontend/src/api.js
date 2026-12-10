import axios from 'axios';
export const api=axios.create({baseURL:'/api',timeout:15000});
api.interceptors.request.use(config=>{const session=JSON.parse(sessionStorage.getItem('jobflow-session')||'null');if(session?.token)config.headers.Authorization='Bearer '+session.token;return config;});
api.interceptors.response.use(r=>r,e=>{if(e.response?.status===401&&!e.config?.url?.startsWith('/auth/')){sessionStorage.removeItem('jobflow-session');window.location.assign('/login');}return Promise.reject(e);});
export const errorText=e=>e.response?.data?.message||e.message||'Request failed';