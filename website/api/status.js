// GET /api/status : état du serveur Minecraft (MC_HOST, MC_PORT dans les variables d'environnement Vercel).
const { ping } = require("../lib/ping");

module.exports = async (req, res) => {
  const host = process.env.MC_HOST || "localhost";
  const port = parseInt(process.env.MC_PORT || "25565", 10);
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
