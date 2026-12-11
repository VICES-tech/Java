package fr.vices.planning.securite;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Compte les échecs de connexion et de code d'invitation, et bloque pendant
 * {@link #BLOCAGE} quand il y en a trop : on ne peut pas essayer des mots de passe
 * ou des codes au hasard.
 *
 * <ul>
 *   <li>{@value #MAX_PAR_EMAIL} mauvais mots de passe pour un même e-mail ;</li>
 *   <li>{@value #MAX_PAR_ADRESSE} échecs de connexion depuis une même adresse IP
 *       (quelqu'un qui essaie plusieurs comptes) ;</li>
 *   <li>{@value #MAX_CODES} mauvais codes d'invitation ou d'installation depuis une même adresse IP.</li>
 * </ul>
 *
 * Les compteurs sont en mémoire : ils repartent de zéro si le serveur redémarre, ce qui suffit ici.
 */
@Component
public class LimiteurTentatives {

    public static final int MAX_PAR_EMAIL = 5;
    public static final int MAX_PAR_ADRESSE = 20;
    public static final int MAX_CODES = 10;
    /** Les échecs plus anciens que cette durée sont oubliés. */
    public static final Duration FENETRE = Duration.ofMinutes(15);
    /** Durée du blocage une fois la limite atteinte. */
    public static final Duration BLOCAGE = Duration.ofMinutes(15);

    /** Au-delà de ce nombre de compteurs, on fait le ménage des compteurs périmés. */
    private static final int TAILLE_AVANT_MENAGE = 10_000;

    private record Compteur(int echecs, Instant debut, Instant bloqueJusqua) {

        boolean perime(Instant maintenant) {
            Instant fin = debut.plus(FENETRE);
            if (bloqueJusqua != null && bloqueJusqua.isAfter(fin)) {
                fin = bloqueJusqua;
            }
            return !maintenant.isBefore(fin);
        }
    }

    private final Map<String, Compteur> compteurs = new ConcurrentHashMap<>();
    private final Clock horloge;

    public LimiteurTentatives() {
        this(Clock.systemUTC());
    }

    LimiteurTentatives(Clock horloge) {
        this.horloge = horloge;
    }

    // ---------------------------------------------------------------- connexion

    /** Temps à attendre avant de pouvoir réessayer de se connecter, ou zéro. */
    public Duration attenteConnexion(String adresse, String email) {
        Duration parAdresse = attente("adresse:" + adresse);
        Duration parEmail = attente("email:" + ServiceComptes.normaliserEmail(email));
        return parAdresse.compareTo(parEmail) >= 0 ? parAdresse : parEmail;
    }

    public void echecConnexion(String adresse, String email) {
        compter("adresse:" + adresse, MAX_PAR_ADRESSE);
        compter("email:" + ServiceComptes.normaliserEmail(email), MAX_PAR_EMAIL);
    }

    /** Une connexion réussie efface les échecs de cet e-mail (pas ceux de l'adresse IP). */
    public void succesConnexion(String email) {
        compteurs.remove("email:" + ServiceComptes.normaliserEmail(email));
    }

    // ---------------------------------------------------------------- codes

    /** Temps à attendre avant de pouvoir réessayer un code d'invitation ou d'installation, ou zéro. */
    public Duration attenteCode(String adresse) {
        return attente("code:" + adresse);
    }

    public void echecCode(String adresse) {
        compter("code:" + adresse, MAX_CODES);
    }

    // ---------------------------------------------------------------- outils

    /** Message affiché quand on est bloqué, ex. « réessaie dans 12 minutes ». */
    public static String message(Duration attente) {
        long minutes = Math.max(1, (attente.toSeconds() + 59) / 60);
        return "Trop de tentatives : réessaie dans " + minutes + (minutes > 1 ? " minutes" : " minute");
    }

    /** Oublie tous les compteurs (utilisé par les tests). */
    public void reinitialiser() {
        compteurs.clear();
    }

    private Duration attente(String cle) {
        Instant maintenant = horloge.instant();
        Compteur compteur = compteurs.get(cle);
        if (compteur == null || compteur.bloqueJusqua() == null || !maintenant.isBefore(compteur.bloqueJusqua())) {
            return Duration.ZERO;
        }
        return Duration.between(maintenant, compteur.bloqueJusqua());
    }

    private void compter(String cle, int maximum) {
        Instant maintenant = horloge.instant();
        compteurs.compute(cle, (k, ancien) -> {
            Compteur compteur = ancien == null || ancien.perime(maintenant)
                    ? new Compteur(0, maintenant, null)
                    : ancien;
            int echecs = compteur.echecs() + 1;
            Instant bloqueJusqua = echecs >= maximum ? maintenant.plus(BLOCAGE) : compteur.bloqueJusqua();
            return new Compteur(echecs, compteur.debut(), bloqueJusqua);
        });
        if (compteurs.size() > TAILLE_AVANT_MENAGE) {
            compteurs.values().removeIf(compteur -> compteur.perime(maintenant));
        }
    }
}
