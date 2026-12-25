package com.thefineprint.platform.understand;

import static org.assertj.core.api.Assertions.assertThat;

import com.thefineprint.core.api.analysis.Block;
import com.thefineprint.core.api.analysis.Clause;
import com.thefineprint.core.api.text.Span;
import org.junit.jupiter.api.Test;

class SegmenterTest {

    private static StructuredDocument read(String text) {
        return Segmenter.segment(Paper.print(text));
    }

    private static Clause labelled(StructuredDocument document, String label) {
        return document.uniqueLabel(label).orElseThrow();
    }

    @Test
    void buildsTheOutlineFromPrintedNumbers() {
        StructuredDocument document = read("""
                # Example Policy

                * 1. Definitions

                1.1 "Hospital" means a place of care.

                1.2 "Illness" means a sickness.

                * 2. Exclusions

                * 2.1 Cosmetic surgery

                Cosmetic surgery is excluded.""");
        assertThat(document.title()).isEqualTo("Example Policy");
        assertThat(labelled(document, "1.2").parentId()).isEqualTo(labelled(document, "1").id());
        Clause cosmetic = labelled(document, "2.1");
        assertThat(document.headingPath(cosmetic.id())).containsExactly("2 Exclusions", "2.1 Cosmetic surgery");
        assertThat(cosmetic.blocks()).extracting(Block::kind)
                .containsExactly(Block.Kind.HEADING, Block.Kind.PARAGRAPH);
    }

    @Test
    void understandsSectionsWithRestartingNumbers() {
        StructuredDocument document = read("""
                # Section A: Benefits

                1. Room charges are paid.

                2. Ambulance charges are paid.

                # Section B: Exclusions

                1. War is excluded.""");
        assertThat(document.uniqueLabel("1")).as("two clauses carry this number").isEmpty();
        Clause last = document.clauses().getLast();
        assertThat(document.headingPath(last.id())).containsExactly("Section B Exclusions", "1");
    }

    @Test
    void readsAHeadingThatRunsIntoItsText() {
        assertThat(labelled(read("4.1 Grace period: Thirty days are allowed.\n\n4.2 Other text here."), "4.1").heading())
                .isEqualTo("Grace period");
    }

    @Test
    void doesNotMistakeQuantitiesOrReferencesForLabels() {
        StructuredDocument document = read("""
                1. The first rule applies.

                30 days are allowed for payment.

                Section 4 applies to every claim made.""");
        assertThat(document.clauses()).extracting(Clause::label).containsExactly("1");
    }

    @Test
    void aTableOfContentsIsNotAProvision() {
        StructuredDocument document = read("""
                * Contents

                1. Definitions ........ 2

                2. Exclusions ........ 5
                ---
                * 1. Definitions

                Words have their usual meaning.""");
        assertThat(labelled(document, "1").pageFrom()).isEqualTo(2);
        assertThat(document.clauses().getFirst().blocks()).allMatch(b -> b.kind() == Block.Kind.CONTENTS);
    }

    @Test
    void everyBlockIsExactlyTheTextAtItsPlace() {
        StructuredDocument document = read("""
                * 1. बीमा 😀

                दावे की सूचना 24 घंटे में दें।

                2. Second.""");
        assertThat(document.blocks()).isNotEmpty().allSatisfy(b ->
                assertThat(document.canonical().slice(b.span())).isEqualTo(b.text()));
        Block hindi = document.blocks().get(1);
        int at = hindi.text().indexOf("24");
        Span span = hindi.locate(at, at + 2);
        assertThat(document.canonical().slice(span)).isEqualTo("24");
    }
}
