// Adresse affichée sur le site : à modifier ici (et MC_HOST / MC_PORT côté Vercel pour l'état en direct).
const SERVER_ADDRESS = "play.bixbite.fr";

document.querySelectorAll("[data-ip]").forEach((el) => (el.textContent = SERVER_ADDRESS));

document.querySelectorAll("[data-copy]").forEach((button) => {
  button.addEventListener("click", async () => {
    const note = document.querySelector(".copied");
    try {
      await navigator.clipboard.writeText(SERVER_ADDRESS);
      if (note) note.textContent = "Adresse copiée.";
    } catch {
      if (note) note.textContent = "Copie impossible, sélectionne l'adresse à la main.";
    }
    setTimeout(() => note && (note.textContent = ""), 2500);
  });
});

const screen = document.querySelector("[data-status]");
if (screen) {
  fetch("/api/status")
    .then((r) => r.json())
    .then((s) => {
      screen.innerHTML = s.online
        ? `<div><span class="lamp on"></span>EN LIGNE</div><div>Joueurs : ${s.players} / ${s.max}</div>`
        : `<div><span class="lamp off"></span>HORS LIGNE</div>`;
    })
    .catch(() => (screen.innerHTML = `<span class="lamp off"></span>HORS LIGNE`));
}
