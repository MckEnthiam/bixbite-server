// GET /api/status : état du serveur Minecraft (MC_HOST, MC_PORT dans les variables d'environnement Vercel).
// Sans MC_PORT, l'enregistrement SRV _minecraft._tcp de MC_HOST est suivi, comme le fait le jeu (tunnel playit).
const dns = require("dns").promises;
const { ping } = require("../lib/ping");

async function target(host) {
  if (process.env.MC_PORT) {
    return { host, port: parseInt(process.env.MC_PORT, 10) };
  }
  try {
    const [srv] = await dns.resolveSrv("_minecraft._tcp." + host);
    if (srv) return { host: srv.name, port: srv.port };
  } catch (err) {
    // pas de SRV : port par défaut
  }
  return { host, port: 25565 };
}

module.exports = async (req, res) => {
  const { host, port } = await target(process.env.MC_HOST || "mc.ethiam.space");
  res.setHeader("Content-Type", "application/json; charset=utf-8");
  res.setHeader("Cache-Control", "s-maxage=30, stale-while-revalidate=60");
  try {
    const status = await ping(host, port);
    res.statusCode = 200;
    res.end(JSON.stringify({
      online: true,
      players: status.players ? status.players.online : 0,
      max: status.players ? status.players.max : 0,
      version: status.version ? status.version.name : null,
    }));
  } catch (err) {
    res.statusCode = 200;
    res.end(JSON.stringify({ online: false }));
  }
};
