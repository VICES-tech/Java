package fr.vices.planning.securite;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import org.springframework.http.HttpMethod;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Placé juste avant la vérification du mot de passe : si l'e-mail ou l'adresse IP
 * est bloqué, la tentative est refusée (erreur 429) sans même regarder le mot de passe.
 */
class FiltreLimiteConnexion extends OncePerRequestFilter {

    private static final RequestMatcher CONNEXION =
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/connexion");

    private final LimiteurTentatives limiteur;

    FiltreLimiteConnexion(LimiteurTentatives limiteur) {
        this.limiteur = limiteur;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest requete) {
        return !CONNEXION.matches(requete);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requete, HttpServletResponse reponse, FilterChain suite)
            throws ServletException, IOException {
        Duration attente = limiteur.attenteConnexion(requete.getRemoteAddr(), requete.getParameter("email"));
        if (attente.isZero()) {
            suite.doFilter(requete, reponse);
            return;
        }
        long secondes = (attente.toMillis() + 999) / 1000;   // arrondi à la seconde supérieure
        reponse.setHeader("Retry-After", String.valueOf(secondes));
        ConfigurationSecurite.repondre(reponse, 429, LimiteurTentatives.message(attente));
    }
}
