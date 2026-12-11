package fr.vices.planning.musique;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import fr.vices.planning.musique.ImportChants.Lecture;
import fr.vices.planning.musique.ImportChants.LigneLue;
import org.junit.jupiter.api.Test;

class ImportChantsTest {

    @Test
    void litDesLignesSepareesParDesPointsVirgules() {
        Lecture lecture = ImportChants.lire("""
                recueil;numéro;titre;tonalité
                JEM;245;Premier titre;G
                ATG;12;Deuxième titre;Sol
                JEM;300;Sans tonalité
                """);
        assertThat(lecture.ignorees()).isEmpty();
        assertThat(lecture.lignes()).containsExactly(
                new LigneLue(2, "JEM", "245", "Premier titre", "G"),
                new LigneLue(3, "ATG", "12", "Deuxième titre", "Sol"),
                new LigneLue(4, "JEM", "300", "Sans tonalité", null));
    }

    @Test
    void litUnCopierCollerDepuisUnTableur() {
        // tabulations, guillemets, espaces, marque d'encodage d'Excel au début
        Lecture lecture = ImportChants.lire("﻿JEM\t 7 \t\"Titre ; avec point-virgule\"\tAm\r\nATG\t\t\"Sans numéro\"\t\r\n");
        assertThat(lecture.lignes()).containsExactly(
                new LigneLue(1, "JEM", "7", "Titre ; avec point-virgule", "Am"),
                new LigneLue(2, "ATG", null, "Sans numéro", null));
    }

    @Test
    void ecarteLesLignesInvalidesEnDisantPourquoi() {
        Lecture lecture = ImportChants.lire("""
                # une remarque, ignorée

                JEM;1;Bon titre;D
                JEM;2
                JEM;3;;G
                JEM;4;Titre;H
                """);
        assertThat(lecture.lignes()).extracting(LigneLue::titre).containsExactly("Bon titre");
        assertThat(lecture.ignorees()).extracting(ImportChants.LigneIgnoree::numeroLigne).containsExactly(4, 5, 6);
        assertThat(lecture.ignorees().get(0).raison()).startsWith("Il faut au moins trois colonnes");
        assertThat(lecture.ignorees().get(1).raison()).isEqualTo("Titre manquant");
        assertThat(lecture.ignorees().get(2).raison()).startsWith("Tonalité inconnue : « H »");
    }

    @Test
    void refuseUneListeTropLongue() {
        String trop = "JEM;1;Titre;G\n".repeat(ImportChants.MAX_LIGNES + 1);
        assertThatThrownBy(() -> ImportChants.lire(trop)).hasMessageStartingWith("Liste trop longue");
    }
}
