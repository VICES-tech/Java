package fr.vices.planning.web;

import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** On ne peut pas essayer des mots de passe ou des codes d'invitation au hasard. */
class LimiteTentativesTest extends TestAvecComptes {

    private ResultActions seConnecter(String email, String motDePasse) throws Exception {
        return mvc.perform(post("/api/connexion").with(csrf()).param("email", email).param("motDePasse", motDePasse));
    }

    private ResultActions sInscrire(String code, String email) throws Exception {
        return mvc.perform(post("/api/inscription").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nom\":\"%s\",\"email\":\"%s\",\"motDePasse\":\"motdepasse1\",\"code\":\"%s\"}"
                        .formatted(email.substring(0, email.indexOf('@')), email, code)));
    }

    @Test
    void apresCinqMauvaisMotsDePasseLeCompteEstBloque() throws Exception {
        inscrireAdmin("Fabien", "fabien@exemple.fr");
        for (int i = 0; i < 5; i++) {
            seConnecter("fabien@exemple.fr", "pas-le-bon-" + i).andExpect(status().isUnauthorized());
        }

        // même le bon mot de passe est refusé pendant le blocage
        seConnecter("fabien@exemple.fr", MOT_DE_PASSE)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", matchesPattern("8[6-9][0-9]|900")))
                .andExpect(jsonPath("$.message").value("Trop de tentatives : réessaie dans 15 minutes"));
    }

    @Test
    void uneConnexionReussieRemetLeCompteurAZero() throws Exception {
        inscrireAdmin("Fabien", "fabien@exemple.fr");
        for (int tour = 0; tour < 3; tour++) {
            for (int i = 0; i < 4; i++) {
                seConnecter("fabien@exemple.fr", "faute-de-frappe").andExpect(status().isUnauthorized());
            }
            seConnecter("fabien@exemple.fr", MOT_DE_PASSE).andExpect(status().isNoContent());
        }
    }

    @Test
    void lesCodesDInvitationNeSeDevinentPas() throws Exception {
        Connexion fabien = inscrireAdmin("Fabien", "fabien@exemple.fr");
        String vraiCode = json.readTree(mvc.perform(en(fabien, post("/api/invitations")))
                .andReturn().getResponse().getContentAsString()).get("code").asString();

        for (int i = 0; i < 10; i++) {
            sInscrire("aaaa-bbbb-ccc" + i, "intrus@exemple.fr").andExpect(status().isForbidden());
        }
        // bloqué, même avec le bon code
        sInscrire(vraiCode, "marie@exemple.fr")
                .andExpect(status().isTooManyRequests())
                .andExpect(status().reason("Trop de tentatives : réessaie dans 15 minutes"));
    }

    @Test
    void unEmailDejaPrisNeCompteCommeUnEchecDeCode() throws Exception {
        Connexion fabien = inscrireAdmin("Fabien", "fabien@exemple.fr");
        String vraiCode = json.readTree(mvc.perform(en(fabien, post("/api/invitations")))
                .andReturn().getResponse().getContentAsString()).get("code").asString();

        for (int i = 0; i < 12; i++) {
            sInscrire(vraiCode, "fabien@exemple.fr").andExpect(status().isConflict());
        }
        sInscrire(vraiCode, "marie@exemple.fr").andExpect(status().isCreated());
    }
}
