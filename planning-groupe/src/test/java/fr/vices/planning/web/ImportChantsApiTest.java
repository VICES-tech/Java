package fr.vices.planning.web;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.node.JsonNodeFactory;

/** Un administrateur ajoute d'un coup toute la liste d'un recueil (titres, numéros, tonalités). */
class ImportChantsApiTest extends TestAvecComptes {

    private Connexion admin;

    @BeforeEach
    void connecter() throws Exception {
        admin = inscrireAdmin("Fabien", "fabien@exemple.fr");
    }

    private ResultActions importer(Connexion qui, String texte) throws Exception {
        String corps = JsonNodeFactory.instance.objectNode().put("texte", texte).toString();
        return mvc.perform(en(qui, post("/api/chants/import")).contentType(MediaType.APPLICATION_JSON).content(corps));
    }

    @Test
    void importeUneListeEtSauteLesDoublons() throws Exception {
        creer(admin, "/api/chants", "{\"titre\":\"Déjà saisi\",\"recueil\":\"JEM\",\"numero\":\"2\"}");

        importer(admin, """
                recueil;numéro;titre;tonalité
                JEM;1;Premier chant;G
                JEM;2;Déjà saisi à la main;D
                ATG;1;Cantique;Sol
                ATG;1;Cantique en double dans la liste;Sol
                JEM;3;Titre;X
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.crees").value(2))
                .andExpect(jsonPath("$.ignorees.length()").value(3))
                .andExpect(jsonPath("$.ignorees[0].numeroLigne").value(3))
                .andExpect(jsonPath("$.ignorees[0].raison").value("Déjà dans le répertoire"))
                .andExpect(jsonPath("$.ignorees[1].numeroLigne").value(5))
                .andExpect(jsonPath("$.ignorees[2].numeroLigne").value(6));

        mvc.perform(en(admin, get("/api/chants")))
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[?(@.titre=='Premier chant')].tonalite").value("G"))
                .andExpect(jsonPath("$[?(@.titre=='Premier chant')].recueil").value("JEM"))
                .andExpect(jsonPath("$[?(@.titre=='Cantique')].numero").value("1"));

        // relancer le même import ne crée rien de plus
        importer(admin, "JEM;1;Premier chant;G\nATG;1;Cantique;Sol").andExpect(jsonPath("$.crees").value(0));
    }

    @Test
    void reserveAuxAdministrateurs() throws Exception {
        CompteCree marie = creerMembre(admin, "Marie", "marie@exemple.fr");
        Connexion sessionMarie = connecter("marie@exemple.fr", marie.motDePasseProvisoire());
        importer(sessionMarie, "JEM;1;Premier chant;G").andExpect(status().isForbidden());
        mvc.perform(en(admin, get("/api/chants"))).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void refuseUneListeTropLongue() throws Exception {
        importer(admin, "JEM;1;Titre;G\n".repeat(5_001))
                .andExpect(status().isBadRequest())
                .andExpect(status().reason(startsWith("Liste trop longue")));
    }
}
