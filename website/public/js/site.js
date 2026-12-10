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

const notice = document.querySelector("[data-status]");
if (notice) {
  const show = (s) => {
    const on = s && s.online;
    notice.classList.toggle("lit", !!on);
    notice.querySelector(".lantern").src = `/assets/icons/lantern_${on ? "on" : "off"}.svg`;
    notice.querySelector("div").innerHTML = on
      ? `<b>Ouvert</b><span>${s.players} / ${s.max} joueurs</span>`
      : `<b>Fermé</b><span>Le serveur est hors ligne.</span>`;
  };
  fetch("/api/status").then((r) => r.json()).then(show).catch(() => show(null));
}
