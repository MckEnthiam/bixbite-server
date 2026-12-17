// Adresse affichée sur le site : à modifier ici (et MC_HOST / MC_PORT côté Vercel pour l'état en direct).
const SERVER_ADDRESS = "mc.ethiam.space";

document.querySelectorAll("[data-ip]").forEach((el) => (el.textContent = SERVER_ADDRESS));

document.querySelectorAll("[data-copy]").forEach((button) => {
  const label = button.textContent;
  button.addEventListener("click", async () => {
    try {
      await navigator.clipboard.writeText(SERVER_ADDRESS);
      button.textContent = "Copié";
    } catch {
      button.textContent = "Échec";
    }
    setTimeout(() => (button.textContent = label), 1500);
  });
});

const notice = document.querySelector("[data-status]");
if (notice) {
  const show = (s) => {
    const on = s && s.online;
    notice.classList.toggle("lit", !!on);
    notice.querySelector(".lantern").src = `/assets/icons/lantern_${on ? "on" : "off"}.svg`;
    notice.querySelector("div").innerHTML = on
      ? `<b>Ouvert</b><span>${s.players} / ${s.max}</span>`
      : `<b>Fermé</b>`;
  };
  fetch("/api/status").then((r) => r.json()).then(show).catch(() => show(null));
}
