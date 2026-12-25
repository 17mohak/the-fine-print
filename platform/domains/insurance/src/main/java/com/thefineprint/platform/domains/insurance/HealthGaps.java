package com.thefineprint.platform.domains.insurance;

import com.thefineprint.core.api.analysis.FindingCandidate;
import com.thefineprint.core.api.analysis.MissingTopic;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Subjects a reader of a health policy would expect, reported when no finding established them. */
final class HealthGaps {

    private record Topic(String ruleId, String title, Pattern mention, String whereToLook) {
    }

    private static final String INSURER = "The policy schedule, the customer information sheet, or the insurer.";

    private static final List<Topic> TOPICS = List.of(
            new Topic("room-rent", "Limit on the hospital room", Rule.words("room rent|room charges"), INSURER),
            new Topic("co-payment", "Your share of each claim (co-payment)", Rule.words("co-?pay"), INSURER),
            new Topic("pre-existing-waiting", "Waiting period for conditions you already had",
                    Rule.words("pre-?existing"), INSURER),
            new Topic("pre-post-hospitalisation", "Costs before admission and after discharge",
                    Rule.words("pre-?hospitali[sz]ation|post-?hospitali[sz]ation"), INSURER),
            new Topic("claim-notice", "How soon to tell the insurer about a hospital stay",
                    Rule.words("intimat|notice of (?:a )?claim"), "The claims section of the insurer's website or helpline."),
            new Topic("claim-documents", "How soon to send the claim papers", Rule.words("claim form"),
                    "The claim form usually states it."),
            new Topic("grace", "Extra days to pay the renewal premium", Rule.words("grace period"), INSURER),
            new Topic("grievance", "How to complain", Rule.words("grievance|complaint"),
                    "The insurer's grievance officer; insurers publish the contact."));

    private HealthGaps() {
    }

    static List<MissingTopic> find(String text, List<FindingCandidate> found) {
        List<MissingTopic> missing = new ArrayList<>();
        boolean schedule = Rule.words("\\bpolicy schedule\\b|\\bschedule of (?:insurance|benefits)\\b").matcher(text).find();
        boolean sumInsured = Rule.words("sum insured\\s*(?:\\([^)]*\\))?\\s*[:\\-–]?\\s*(?:rs|₹|inr)").matcher(text).find();
        if (schedule && !sumInsured) {
            missing.add(new MissingTopic("schedule", "Your own figures",
                    "The document points to a policy schedule for the sum insured, the start date, the people covered and "
                            + "any special conditions. We did not find those figures in this file.",
                    "The policy schedule, usually a separate page or two sent with the policy."));
        }
        for (Topic topic : TOPICS) {
            if (found.stream().noneMatch(f -> f.ruleId().equals(topic.ruleId()))) {
                boolean mentioned = topic.mention().matcher(text).find();
                missing.add(new MissingTopic(topic.ruleId(), topic.title(), mentioned
                        ? "The subject is mentioned, but we did not find a clear figure or rule for it."
                        : "We did not find this subject in the text we could read. That does not mean there is no such "
                                + "rule.", topic.whereToLook()));
            }
        }
        return missing;
    }
}
