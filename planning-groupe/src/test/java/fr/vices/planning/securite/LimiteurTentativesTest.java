package fr.vices.planning.securite;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class LimiteurTentativesTest {

    /** Une horloge qu'on avance à la main. */
    private static class Horloge extends Clock {
        private Instant maintenant = Instant.parse("2026-12-12T20:00:00Z");

        void avancer(Duration duree) {
            maintenant = maintenant.plus(duree);
        }

        @Override
        public Instant instant() {
            return maintenant;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }

    private final Horloge horloge = new Horloge();
    private final LimiteurTentatives limiteur = new LimiteurTentatives(horloge);

    private void echouer(int fois, String adresse, String email) {
        for (int i = 0; i < fois; i++) {
            limiteur.echecConnexion(adresse, email);
        }
    }

    @Test
    void bloqueUnEmailApresCinqMauvaisMotsDePasse() {
        echouer(4, "1.2.3.4", "marie@exemple.fr");
        assertThat(limiteur.attenteConnexion("1.2.3.4", "marie@exemple.fr")).isZero();

        echouer(1, "1.2.3.4", "marie@exemple.fr");
        assertThat(limiteur.attenteConnexion("1.2.3.4", "Marie@Exemple.fr ")).isEqualTo(Duration.ofMinutes(15));
        // depuis un autre appareil aussi : c'est le compte qui est protégé
        assertThat(limiteur.attenteConnexion("5.6.7.8", "marie@exemple.fr")).isEqualTo(Duration.ofMinutes(15));
        // un autre compte n'est pas touché
        assertThat(limiteur.attenteConnexion("5.6.7.8", "lucas@exemple.fr")).isZero();
    }

    @Test
    void leBlocageSArreteAuBoutDeQuinzeMinutes() {
        echouer(5, "1.2.3.4", "marie@exemple.fr");
        horloge.avancer(Duration.ofMinutes(14));
        assertThat(limiteur.attenteConnexion("1.2.3.4", "marie@exemple.fr")).isEqualTo(Duration.ofMinutes(1));
        horloge.avancer(Duration.ofMinutes(1));
        assertThat(limiteur.attenteConnexion("1.2.3.4", "marie@exemple.fr")).isZero();
    }

    @Test
    void lesVieuxEchecsSontOublies() {
        echouer(4, "1.2.3.4", "marie@exemple.fr");
        horloge.avancer(Duration.ofMinutes(16));
        echouer(4, "1.2.3.4", "marie@exemple.fr");
        assertThat(limiteur.attenteConnexion("1.2.3.4", "marie@exemple.fr")).isZero();
    }

    @Test
    void uneConnexionReussieEffaceLesEchecsDeLEmail() {
        echouer(4, "1.2.3.4", "marie@exemple.fr");
        limiteur.succesConnexion("marie@exemple.fr");
        echouer(4, "1.2.3.4", "marie@exemple.fr");
        assertThat(limiteur.attenteConnexion("1.2.3.4", "marie@exemple.fr")).isZero();
    }

    @Test
    void bloqueUneAdresseQuiEssaieBeaucoupDeComptes() {
        for (int i = 0; i < LimiteurTentatives.MAX_PAR_ADRESSE; i++) {
            limiteur.echecConnexion("1.2.3.4", "compte" + i + "@exemple.fr");
        }
        assertThat(limiteur.attenteConnexion("1.2.3.4", "nouveau@exemple.fr")).isEqualTo(Duration.ofMinutes(15));
        assertThat(limiteur.attenteConnexion("5.6.7.8", "nouveau@exemple.fr")).isZero();
    }

    @Test
    void bloqueLesCodesApresDixEssais() {
        for (int i = 0; i < 9; i++) {
            limiteur.echecCode("1.2.3.4");
        }
        assertThat(limiteur.attenteCode("1.2.3.4")).isZero();
        limiteur.echecCode("1.2.3.4");
        assertThat(limiteur.attenteCode("1.2.3.4")).isEqualTo(Duration.ofMinutes(15));
        assertThat(limiteur.attenteCode("5.6.7.8")).isZero();
    }

    @Test
    void messageLisible() {
        assertThat(LimiteurTentatives.message(Duration.ofMinutes(15)))
                .isEqualTo("Trop de tentatives : réessaie dans 15 minutes");
        assertThat(LimiteurTentatives.message(Duration.ofSeconds(61)))
                .isEqualTo("Trop de tentatives : réessaie dans 2 minutes");
        assertThat(LimiteurTentatives.message(Duration.ofSeconds(5)))
                .isEqualTo("Trop de tentatives : réessaie dans 1 minute");
    }
}
