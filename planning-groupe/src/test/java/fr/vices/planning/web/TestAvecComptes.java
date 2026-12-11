package fr.vices.planning.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import fr.vices.planning.depot.ChantDepot;
import fr.vices.planning.depot.EvenementDepot;
import fr.vices.planning.depot.InvitationDepot;
import fr.vices.planning.depot.MembreDepot;
import fr.vices.planning.depot.PieceJointeDepot;
import fr.vices.planning.securite.LimiteurTentatives;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Base commune des tests de l'API : une base vidée avant chaque test (H2 en mémoire,
 * ou PostgreSQL, voir application-test.properties), et de quoi créer des comptes
 * et se connecter comme le ferait un navigateur.
 */
@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
abstract class TestAvecComptes {

    protected static final String MOT_DE_PASSE = "motdepasse-de-test";

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected ObjectMapper json;

    @Autowired
    protected MembreDepot membres;

    @Autowired
    private EvenementDepot evenements;

    @Autowired
    private PieceJointeDepot piecesJointes;

    @Autowired
    private ChantDepot chants;

    @Autowired
    protected InvitationDepot invitations;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private LimiteurTentatives limiteur;

    @BeforeEach
    void viderLaBase() {
        limiteur.reinitialiser();
        jdbc.update("delete from spring_session");
        invitations.deleteAll();
        evenements.deleteAll();
        piecesJointes.deleteAll();
        chants.deleteAll();
        membres.deleteAll();
    }

    /**
     * Un navigateur connecté : le cookie de session que le serveur lui a donné à la connexion.
     * Comme dans un vrai navigateur, c'est ce cookie qui fait reconnaître le membre.
     */
    protected record Connexion(Cookie cookie) {
    }

    /** Ajoute à une requête le cookie de session du membre connecté et le jeton anti-CSRF. */
    protected <B extends AbstractMockHttpServletRequestBuilder<B>> B en(Connexion connexion, B requete) {
        return requete.cookie(connexion.cookie()).with(csrf());
    }

    /** Crée le tout premier compte (l'administrateur) et le connecte. */
    protected Connexion inscrireAdmin(String nom, String email) throws Exception {
        mvc.perform(post("/api/inscription").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\":\"%s\",\"email\":\"%s\",\"motDePasse\":\"%s\"}"
                                .formatted(nom, email, MOT_DE_PASSE)))
                .andExpect(status().isCreated());
        return connecter(email, MOT_DE_PASSE);
    }

    protected Connexion connecter(String email, String motDePasse) throws Exception {
        Cookie cookie = mvc.perform(post("/api/connexion").with(csrf())
                        .param("email", email).param("motDePasse", motDePasse))
                .andExpect(status().isNoContent())
                .andReturn().getResponse().getCookie("SESSION");
        assertThat(cookie).as("cookie de session après la connexion").isNotNull();
        return new Connexion(cookie);
    }

    /** Un compte créé par un administrateur : son identifiant et son mot de passe provisoire. */
    protected record CompteCree(long id, String motDePasseProvisoire) {
    }

    protected CompteCree creerMembre(Connexion admin, String nom, String email) throws Exception {
        String reponse = mvc.perform(en(admin, post("/api/membres")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\":\"%s\",\"email\":\"%s\"}".formatted(nom, email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode noeud = json.readTree(reponse);
        return new CompteCree(noeud.get("membre").get("id").asLong(),
                noeud.get("motDePasseProvisoire").asString());
    }

    /** Envoie une création (POST) et renvoie l'identifiant de ce qui a été créé. */
    protected long creer(Connexion session, String url, String corps) throws Exception {
        String reponse = mvc.perform(en(session, post(url)).contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(reponse).get("id").asLong();
    }
}
