// NewsInvest: guarda só o último resumo, já cifrado. PUT com a senha de envio, GET com a de leitura.
// Segredos LER e ENVIAR: o SHA-256 (hex) de cada senha. KV: armazenamento com o resumo na chave "atual".
const sha = async s => [...new Uint8Array(await crypto.subtle.digest('SHA-256', new TextEncoder().encode(s)))].map(b => b.toString(16).padStart(2, '0')).join('');
const nada = () => new Response('nao encontrado', { status: 404, headers: { 'cache-control': 'no-store' } });
export default {
  async fetch(r, env) {
    if (new URL(r.url).pathname !== '/resumo') return nada();
    const h = await sha((r.headers.get('authorization') || '').replace(/^Bearer /, ''));
    if (r.method === 'GET' && h === env.LER) {
      const b = await env.KV.get('atual', 'arrayBuffer');
      return b ? new Response(b, { headers: { 'content-type': 'application/octet-stream', 'cache-control': 'no-store' } }) : new Response(null, { status: 204 });
    }
    if (r.method === 'PUT' && h === env.ENVIAR) {
      const b = await r.arrayBuffer();
      if (b.byteLength < 100 || b.byteLength > 1e6) return new Response('tamanho', { status: 400 });
      await env.KV.put('atual', b);
      return new Response('ok ' + b.byteLength);
    }
    return nada();
  },
};
