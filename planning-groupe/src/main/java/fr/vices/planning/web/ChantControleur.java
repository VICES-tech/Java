package fr.vices.planning.web;

import fr.vices.planning.depot.ChantDepot;
import fr.vices.planning.depot.EvenementDepot;
import fr.vices.planning.depot.PieceJointeDepot;
import fr.vices.planning.fichiers.StockageFichiers;
import fr.vices.planning.modele.Chant;
import fr.vices.planning.modele.Evenement;
import fr.vices.planning.modele.PieceJointe;
import fr.vices.planning.musique.ImportChants;
import fr.vices.planning.securite.MembreCourant;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * API du répertoire de chants : /api/chants
 * Tout le monde peut ajouter un chant ; seuls les administrateurs le modifient ou le suppriment.
 */
@RestController
@RequestMapping("/api/chants")
public class ChantControleur {

    /** Données envoyées par l'interface pour créer ou modifier un chant. */
    public record ChantRequete(
            @NotBlank(message = "Le titre est obligatoire") String titre,
            String artiste,
            String tonalite,
            Integer tempo,
            @Size(max = 100, message = "Nom de recueil trop long (100 caractères maximum)") String recueil,
            @Size(max = 20, message = "Numéro trop long (20 caractères maximum)") String numero,
            String contenu) {
    }

    /** Liste de chants collée depuis un tableur (voir {@link ImportChants}). */
    public record ImportRequete(String texte) {
    }

    /** Bilan d'un import : combien de chants créés, et quelles lignes ont été écartées. */
    public record ImportResultat(int crees, List<ImportChants.LigneIgnoree> ignorees) {
    }

    private final ChantDepot chants;
    private final EvenementDepot evenements;
    private final PieceJointeDepot piecesJointes;
    private final StockageFichiers stockage;
    private final MembreCourant membreCourant;

    public ChantControleur(ChantDepot chants, EvenementDepot evenements, PieceJointeDepot piecesJointes,
                           StockageFichiers stockage, MembreCourant membreCourant) {
        this.chants = chants;
        this.evenements = evenements;
        this.piecesJointes = piecesJointes;
        this.stockage = stockage;
        this.membreCourant = membreCourant;
    }

    @GetMapping
    public List<Chant> lister() {
        return chants.findAllByOrderByTitreAsc();
    }

    @GetMapping("/{id}")
    public Chant lire(@PathVariable Long id) {
        return trouver(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Chant creer(@Valid @RequestBody ChantRequete requete) {
        Chant chant = new Chant(requete.titre().trim(), requete.artiste(),
                requete.tonalite(), requete.contenu());
        chant.setTempo(requete.tempo());
        chant.setRecueil(nettoyer(requete.recueil()));
        chant.setNumero(nettoyer(requete.numero()));
        return chants.save(chant);
    }

    /**
     * Ajoute d'un coup toute une liste de chants (titre, recueil, numéro, tonalité), sans paroles.
     * Un chant déjà présent (même recueil et même numéro, ou même recueil et même titre) est sauté.
     */
    @PostMapping("/import")
    @Transactional
    public ImportResultat importer(@RequestBody ImportRequete requete) {
        membreCourant.exigerAdmin();
        ImportChants.Lecture lecture;
        try {
            lecture = ImportChants.lire(requete.texte());
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
        Set<String> dejaLa = new HashSet<>();
        chants.findAll().forEach(chant -> dejaLa.add(cle(chant.getRecueil(), chant.getNumero(), chant.getTitre())));

        List<ImportChants.LigneIgnoree> ignorees = new ArrayList<>(lecture.ignorees());
        List<Chant> nouveaux = new ArrayList<>();
        for (ImportChants.LigneLue ligne : lecture.lignes()) {
            if (!dejaLa.add(cle(ligne.recueil(), ligne.numero(), ligne.titre()))) {
                ignorees.add(new ImportChants.LigneIgnoree(ligne.numeroLigne(),
                        String.join(" ; ", Objects.requireNonNullElse(ligne.recueil(), ""),
                                Objects.requireNonNullElse(ligne.numero(), ""), ligne.titre()),
                        "Déjà dans le répertoire"));
                continue;
            }
            Chant chant = new Chant(ligne.titre(), null, ligne.tonalite(), null);
            chant.setRecueil(ligne.recueil());
            chant.setNumero(ligne.numero());
            nouveaux.add(chant);
        }
        chants.saveAll(nouveaux);
        ignorees.sort(Comparator.comparingInt(ImportChants.LigneIgnoree::numeroLigne));
        return new ImportResultat(nouveaux.size(), ignorees);
    }

    /** Ce qui identifie un chant de recueil : recueil + numéro, ou recueil + titre s'il n'a pas de numéro. */
    private static String cle(String recueil, String numero, String titre) {
        String r = recueil == null ? "" : recueil.trim().toLowerCase(Locale.ROOT);
        return numero != null && !numero.isBlank()
                ? r + "#" + numero.trim().toLowerCase(Locale.ROOT)
                : r + "|" + titre.trim().toLowerCase(Locale.ROOT);
    }

    @PutMapping("/{id}")
    @Transactional
    public Chant modifier(@PathVariable Long id, @Valid @RequestBody ChantRequete requete) {
        membreCourant.exigerAdmin();
        Chant chant = trouver(id);
        chant.setTitre(requete.titre().trim());
        chant.setArtiste(requete.artiste());
        chant.setTonalite(requete.tonalite());
        chant.setTempo(requete.tempo());
        chant.setRecueil(nettoyer(requete.recueil()));
        chant.setNumero(nettoyer(requete.numero()));
        chant.setContenu(requete.contenu());
        return chant;
    }

    /** Enlève les espaces autour ; une case vide devient « rien » (null). */
    static String nettoyer(String texte) {
        return texte == null || texte.isBlank() ? null : texte.trim();
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void supprimer(@PathVariable Long id) {
        membreCourant.exigerAdmin();
        Chant chant = trouver(id);
        for (Evenement e : evenements.findByChantsContaining(chant)) {
            e.getChants().remove(chant);
        }
        List<PieceJointe> fichiers = piecesJointes.findByChantOrderByAjouteLeAsc(chant);
        piecesJointes.deleteAll(fichiers);
        chants.delete(chant);
        fichiers.forEach(pj -> stockage.supprimer(pj.getNomStocke()));
    }

    private Chant trouver(Long id) {
        return chants.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Chant introuvable"));
    }
}
