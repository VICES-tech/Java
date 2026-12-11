package fr.vices.planning.securite;

import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Component;

/**
 * Ferme les sessions ouvertes d'un membre sur ses appareils (téléphone, ordinateur…).
 * Utile quand son mot de passe change ou que son compte est supprimé : un téléphone
 * perdu ou un ancien mot de passe connu de quelqu'un d'autre ne donne plus accès à rien.
 */
@Component
public class SessionsMembre {

    private final FindByIndexNameSessionRepository<? extends Session> sessions;

    public SessionsMembre(FindByIndexNameSessionRepository<? extends Session> sessions) {
        this.sessions = sessions;
    }

    /** Déconnecte le membre partout. */
    public void fermerToutes(String email) {
        fermerSauf(email, null);
    }

    /** Déconnecte le membre partout, sauf sur l'appareil dont la session est donnée. */
    public void fermerSauf(String email, String sessionAGarder) {
        if (email == null) {
            return;
        }
        sessions.findByPrincipalName(email).keySet().stream()
                .filter(id -> !id.equals(sessionAGarder))
                .forEach(sessions::deleteById);
    }
}
