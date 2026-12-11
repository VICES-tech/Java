package fr.vices.planning.modele;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/**
 * Un chant du répertoire : paroles et accords.
 */
@Entity
public class Chant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String titre;

    private String artiste;

    /** Tonalité de référence, ex. « G », « Am », « Sol ». Peut être vide. */
    private String tonalite;

    /** Tempo en battements par minute (BPM). Vide si on ne le connaît pas. */
    private Integer tempo;

    /** Recueil d'où vient le chant, ex. « JEM » (J'aime l'Éternel) ou « ATG » (À toi la gloire). */
    @Column(length = 100)
    private String recueil;

    /** Numéro du chant dans son recueil, ex. « 245 » ou « 12b ». */
    @Column(length = 20)
    private String numero;

    /** Paroles avec accords (lignes d'accords ou format [Am]ChordPro). */
    @Column(length = 50_000)
    private String contenu;

    protected Chant() {
    }

    public Chant(String titre, String artiste, String tonalite, String contenu) {
        this.titre = titre;
        this.artiste = artiste;
        this.tonalite = tonalite;
        this.contenu = contenu;
    }

    public Long getId() {
        return id;
    }

    public String getTitre() {
        return titre;
    }

    public void setTitre(String titre) {
        this.titre = titre;
    }

    public String getArtiste() {
        return artiste;
    }

    public void setArtiste(String artiste) {
        this.artiste = artiste;
    }

    public String getTonalite() {
        return tonalite;
    }

    public void setTonalite(String tonalite) {
        this.tonalite = tonalite;
    }

    public Integer getTempo() {
        return tempo;
    }

    public void setTempo(Integer tempo) {
        this.tempo = tempo;
    }

    public String getRecueil() {
        return recueil;
    }

    public void setRecueil(String recueil) {
        this.recueil = recueil;
    }

    public String getNumero() {
        return numero;
    }

    public void setNumero(String numero) {
        this.numero = numero;
    }

    public String getContenu() {
        return contenu;
    }

    public void setContenu(String contenu) {
        this.contenu = contenu;
    }
}
