package fr.vices.planning.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

/** Les sessions de connexion sont rangées dans la base et se ferment quand il le faut. */
class SessionsTest extends TestAvecComptes {

    @Autowired
    private JdbcTemplate jdbc;

    private int sessionsDe(String email) {
        return jdbc.queryForObject("select count(*) from spring_session where principal_name = ?",
                Integer.class, email);
    }

    @Test
    void uneConnexionEstRangeeDansLaBase() throws Exception {
        inscrireAdmin("Fabien", "fabien@exemple.fr");
        assertThat(sessionsDe("fabien@exemple.fr")).isEqualTo(1);
    }

    @Test
    void changerSonMotDePasseDeconnecteLesAutresAppareils() throws Exception {
        Connexion ordinateur = inscrireAdmin("Fabien", "fabien@exemple.fr");
        Connexion telephone = connecter("fabien@exemple.fr", MOT_DE_PASSE);
        assertThat(sessionsDe("fabien@exemple.fr")).isEqualTo(2);

        mvc.perform(en(ordinateur, post("/api/compte/mot-de-passe")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ancien\":\"%s\",\"nouveau\":\"un-nouveau-secret\"}".formatted(MOT_DE_PASSE)))
                .andExpect(status().isNoContent());

        mvc.perform(en(ordinateur, get("/api/chants"))).andExpect(status().isOk());
        mvc.perform(en(telephone, get("/api/chants"))).andExpect(status().isUnauthorized());
        assertThat(sessionsDe("fabien@exemple.fr")).isEqualTo(1);
    }

    @Test
    void unMotDePasseReinitialiseDeconnecteLeMembrePartout() throws Exception {
        Connexion fabien = inscrireAdmin("Fabien", "fabien@exemple.fr");
        CompteCree marie = creerMembre(fabien, "Marie", "marie@exemple.fr");
        Connexion telephoneMarie = connecter("marie@exemple.fr", marie.motDePasseProvisoire());
        Connexion ordinateurMarie = connecter("marie@exemple.fr", marie.motDePasseProvisoire());

        mvc.perform(en(fabien, post("/api/membres/" + marie.id() + "/mot-de-passe"))).andExpect(status().isOk());

        mvc.perform(en(telephoneMarie, get("/api/chants"))).andExpect(status().isUnauthorized());
        mvc.perform(en(ordinateurMarie, get("/api/chants"))).andExpect(status().isUnauthorized());
        mvc.perform(en(fabien, get("/api/chants"))).andExpect(status().isOk());
        assertThat(sessionsDe("marie@exemple.fr")).isZero();
    }

    @Test
    void unCompteSupprimeNeGardeAucuneSession() throws Exception {
        Connexion fabien = inscrireAdmin("Fabien", "fabien@exemple.fr");
        CompteCree marie = creerMembre(fabien, "Marie", "marie@exemple.fr");
        Connexion sessionMarie = connecter("marie@exemple.fr", marie.motDePasseProvisoire());

        mvc.perform(en(fabien, delete("/api/membres/" + marie.id()))).andExpect(status().isNoContent());

        mvc.perform(en(sessionMarie, get("/api/chants"))).andExpect(status().isUnauthorized());
        assertThat(sessionsDe("marie@exemple.fr")).isZero();
    }
}
