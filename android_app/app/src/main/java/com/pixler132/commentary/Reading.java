package com.pixler132.commentary;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Which commentaries are read and in what order, kept while the app runs (ADR-0015). The first chapter
 * opened asks (ChooseActivity); after that every chapter opens with the same choice, and the reading
 * screen's top row changes it.
 */
final class Reading {
    /** The ticked commentaries. */
    static final Set<Integer> ticked = new LinkedHashSet<>();
    /** Every commentary seen so far, in the order the person put them. */
    private static final List<Integer> order = new ArrayList<>();
    private static boolean chosen;

    private Reading() {}

    static boolean chosen() {
        return chosen;
    }

    /** The commentaries on a chapter, in the person's order; ones not seen before go at the end. */
    static List<Library.Commentary> sorted(List<Library.Commentary> onChapter) {
        for (Library.Commentary commentary : onChapter) {
            if (!order.contains(commentary.id())) {
                order.add(commentary.id());
            }
        }
        List<Library.Commentary> result = new ArrayList<>(onChapter);
        result.sort((a, b) -> Integer.compare(order.indexOf(a.id()), order.indexOf(b.id())));
        return result;
    }

    /** The chooser's answer: these commentaries in this order, with these ticked. */
    static void choose(List<Library.Commentary> inOrder, Set<Integer> tickedNow) {
        // The listed ones take the places they held between them; the rest keep theirs.
        Set<Integer> listed = new HashSet<>();
        for (Library.Commentary commentary : inOrder) {
            listed.add(commentary.id());
        }
        int next = 0;
        for (int i = 0; i < order.size(); i++) {
            if (listed.contains(order.get(i))) {
                order.set(i, inOrder.get(next++).id());
            }
        }
        ticked.removeAll(listed);
        ticked.addAll(tickedNow);
        chosen = true;
    }
}
