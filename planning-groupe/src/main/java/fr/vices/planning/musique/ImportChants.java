package fr.vices.planning.musique;

import java.util.ArrayList;
import java.util.List;

/**
 * Lit une liste de chants collée depuis un tableur, une ligne par chant :
 * <pre>
 * recueil;numéro;titre;tonalité
 * JEM;245;Titre du chant;G
 * </pre>
 * Les colonnes peuvent être séparées par des points-virgules ou par des tabulations
 * (ce que donne un copier-coller depuis Excel ou LibreOffice). La tonalité est facultative.
 * Les lignes vides et celles qui commencent par « # » sont ignorées.
 */
public final class ImportChants {

    /** Au-delà, l'import est refusé : mieux vaut couper la liste en plusieurs fois. */
    public static final int MAX_LIGNES = 5_000;

    /** Une ligne bien lue. {@code numeroLigne} commence à 1, comme dans un tableur. */
    public record LigneLue(int numeroLigne, String recueil, String numero, String titre, String tonalite) {
    }

    /** Une ligne écartée, avec la raison à afficher. */
    public record LigneIgnoree(int numeroLigne, String texte, String raison) {
    }

    public record Lecture(List<LigneLue> lignes, List<LigneIgnoree> ignorees) {
    }

    private ImportChants() {
    }

    public static Lecture lire(String texte) {
        List<LigneLue> lignes = new ArrayList<>();
        List<LigneIgnoree> ignorees = new ArrayList<>();
        if (texte == null) {
            return new Lecture(lignes, ignorees);
        }
        String[] brutes = texte.replace("﻿", "").split("\\R");
        if (brutes.length > MAX_LIGNES) {
            throw new IllegalArgumentException("Liste trop longue : " + MAX_LIGNES
                    + " lignes maximum par import, coupe-la en plusieurs fois.");
        }
        boolean premiere = true;
        for (int i = 0; i < brutes.length; i++) {
            String brute = brutes[i];
            String ligne = brute.trim();
            if (ligne.isEmpty() || ligne.startsWith("#")) {
                continue;
            }
            String[] colonnes = brute.split(brute.contains("\t") ? "\t" : ";", -1);
            boolean entete = premiere && colonnes.length >= 3 && nettoyer(colonnes[2]).equalsIgnoreCase("titre");
            premiere = false;
            if (entete) {
                continue;
            }
            int numeroLigne = i + 1;
            if (colonnes.length < 3) {
                ignorees.add(new LigneIgnoree(numeroLigne, ligne,
                        "Il faut au moins trois colonnes : recueil ; numéro ; titre"));
                continue;
            }
            String recueil = nettoyer(colonnes[0]);
            String numero = nettoyer(colonnes[1]);
            String titre = nettoyer(colonnes[2]);
            String tonalite = colonnes.length > 3 ? nettoyer(colonnes[3]) : "";
            String raison = verifier(recueil, numero, titre, tonalite);
            if (raison != null) {
                ignorees.add(new LigneIgnoree(numeroLigne, ligne, raison));
            } else {
                lignes.add(new LigneLue(numeroLigne, vide(recueil), vide(numero), titre, vide(tonalite)));
            }
        }
        return new Lecture(lignes, ignorees);
    }

    private static String verifier(String recueil, String numero, String titre, String tonalite) {
        if (titre.isEmpty()) {
            return "Titre manquant";
        }
        if (titre.length() > 255) {
            return "Titre trop long (255 caractères maximum)";
        }
        if (recueil.length() > 100) {
            return "Nom de recueil trop long (100 caractères maximum)";
        }
        if (numero.length() > 20) {
            return "Numéro trop long (20 caractères maximum)";
        }
        if (!tonalite.isEmpty() && !Transposeur.estTonalite(tonalite)) {
            return "Tonalité inconnue : « " + tonalite + " » (exemples valables : G, Am, Sol, Mib, F#m)";
        }
        return null;
    }

    /** Enlève les espaces et les guillemets qu'un tableur ajoute autour d'une case. */
    private static String nettoyer(String colonne) {
        String texte = colonne.trim();
        if (texte.length() >= 2 && texte.startsWith("\"") && texte.endsWith("\"")) {
            texte = texte.substring(1, texte.length() - 1).replace("\"\"", "\"").trim();
        }
        return texte;
    }

    private static String vide(String texte) {
        return texte.isEmpty() ? null : texte;
    }
}
