// =====================================================================
// PlanIt — service worker
// Un petit programme que le navigateur garde en arrière-plan une fois l'app installée.
// Il fait une seule chose : si le téléphone n'a plus de réseau, il affiche une page
// « Pas de connexion » au lieu de l'erreur du navigateur.
// Il ne garde aucune donnée du groupe en cache : le planning est toujours à jour.
// =====================================================================

const CACHE = "planit-hors-ligne-v2";
const HORS_LIGNE = "/hors-ligne.html";   // page autonome : son style et son icône sont dedans

self.addEventListener("install", (evenement) => {
    evenement.waitUntil(caches.open(CACHE).then((cache) => cache.add(HORS_LIGNE)));
    self.skipWaiting();   // la nouvelle version prend la main tout de suite
});

self.addEventListener("activate", (evenement) => {
    // supprime les caches des anciennes versions
    evenement.waitUntil(
        caches.keys()
            .then((noms) => Promise.all(noms.filter((nom) => nom !== CACHE).map((nom) => caches.delete(nom))))
            .then(() => self.clients.claim()),
    );
});

self.addEventListener("fetch", (evenement) => {
    // seules les ouvertures de page sont concernées ; tout le reste passe normalement par le réseau
    if (evenement.request.mode !== "navigate") return;
    evenement.respondWith(
        fetch(evenement.request).catch(() => caches.match(HORS_LIGNE)),
    );
});
