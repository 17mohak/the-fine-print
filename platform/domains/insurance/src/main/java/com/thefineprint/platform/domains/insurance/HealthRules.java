package com.thefineprint.platform.domains.insurance;

import static com.thefineprint.core.api.analysis.FindingCategory.AMBIGUITY;
import static com.thefineprint.core.api.analysis.FindingCategory.CANCELLATION;
import static com.thefineprint.core.api.analysis.FindingCategory.COVERAGE;
import static com.thefineprint.core.api.analysis.FindingCategory.DEADLINE;
import static com.thefineprint.core.api.analysis.FindingCategory.DEFINITION;
import static com.thefineprint.core.api.analysis.FindingCategory.DISPUTE;
import static com.thefineprint.core.api.analysis.FindingCategory.FINANCIAL_LIMIT;
import static com.thefineprint.core.api.analysis.FindingCategory.OBLIGATION;
import static com.thefineprint.core.api.analysis.FindingCategory.RENEWAL;
import static com.thefineprint.core.api.analysis.FindingCategory.WAITING_PERIOD;
import static com.thefineprint.core.api.text.PrintedValues.AMOUNT;
import static com.thefineprint.core.api.text.PrintedValues.PERCENTAGE;
import static com.thefineprint.core.api.text.PrintedValues.PERIOD;
import static com.thefineprint.platform.domains.insurance.Rule.rule;

import java.util.List;
import java.util.regex.Pattern;

/**
 * The provisions of a health policy that most often decide what a person is paid. Explanations describe the kind of
 * provision; they never say what the law requires or how a particular claim will go.
 */
final class HealthRules {

    private static final Pattern LIMIT = Pattern.compile("(?:" + PERCENTAGE.pattern()
            + ")(?:\\s+of\\s+(?:the\\s+)?(?i:sum\\s+insured))?|(?:" + AMOUNT.pattern() + ")");

    private static final String NO_ADVICE_ON_CLAIMS = "Whether it applies to a particular illness depends on medical "
            + "facts that are not in this document.";

    static final List<Rule> ALL = List.of(
            // ------------------------------------------------------------------ what is covered
            rule("in-patient", COVERAGE, "Hospital treatment")
                    .when("\\b(?:indemnif\\w+|reimburse|cover(?:ed|s)?|pay)\\b.*\\b(?:hospitali[sz]ation|in-?patient)\\b"
                            + "|\\b(?:hospitali[sz]ation|in-?patient)\\b.*\\b(?:indemnif\\w+|covered|payable)\\b")
                    .unless("\\b(?:not|excluded|pre-?hospital|post-?hospital|ayush|ayurved|domiciliary|day[ -]?care|organ)")
                    .under("in-?patient|hospitali[sz]ation|cover|benefit")
                    .says("The main promise of the policy: it pays for treatment that needs admission to a hospital, up "
                            + "to your sum insured and subject to the other clauses.")
                    .check("Find your sum insured in the policy schedule."),
            rule("pre-post-hospitalisation", COVERAGE, "Costs before admission and after discharge")
                    .when("\\b(?:before|prior to|pre-?hospitali[sz]ation|after|post-?hospitali[sz]ation)\\b"
                            + ".*\\b(?:admission|hospitali[sz]ation|discharge)\\b")
                    .onlyUnder("(?:pre|post)[- ]*(?:and post[- ]*)?hospitali[sz]ation")
                    .needsValue("Period", PERIOD).everyValue()
                    .says("Tests, medicines and consultations shortly before admission and after discharge are paid only "
                            + "inside a fixed window. Periods named here: {v}.")
                    .check("Keep dated bills and prescriptions from before and after the hospital stay."),
            rule("day-care", COVERAGE, "Procedures that need less than a day in hospital")
                    .when("\\bday[ -]?care\\b").unless("\\bnot (?:be )?(?:covered|payable)").under("day[ -]?care")
                    .says("Some procedures are paid for even though you do not stay overnight.")
                    .check("Ask whether your procedure counts as day care before it is done."),
            rule("ayush", COVERAGE, "Ayurveda, Unani, Siddha, Homeopathy and similar")
                    .when("\\b(?:ayush|ayurved\\w*|homeopath\\w*|unani)\\b.*\\b(?:cover|payable|indemnif|reimburs|up to)")
                    .unless("\\bnot (?:be )?(?:covered|payable)|excluded")
                    .says("In-patient treatment under these systems of medicine is included, on the stated conditions.")
                    .check("Check that the hospital meets the policy's description of an AYUSH hospital."),
            rule("ambulance", COVERAGE, "Ambulance")
                    .when("\\bambulance\\b").unless("\\bnot (?:be )?(?:covered|payable)").under("ambulance")
                    .value("Most that is paid", AMOUNT)
                    .says("The cost of an ambulance is paid only up to {v}.")
                    .saysWithoutValue("The policy pays for an ambulance on the stated conditions."),
            rule("restoration", COVERAGE, "Sum insured is refilled after it is used up")
                    .when("\\b(?:restor(?:e|ed|ation)|re-?instate(?:d|ment)?|re-?fill(?:ed)?|recharge)\\b")
                    .onlyUnder("restor|re-?instate|re-?fill|recharge")
                    .says("If claims use up your cover, it is topped up again, on the stated conditions.")
                    .check("See whether the refilled amount can be used for the same illness."),
            rule("bonus", COVERAGE, "Bonus for years without a claim")
                    .when("\\b(?:bonus|claim[- ]free)\\b").onlyUnder("bonus|no claim")
                    .value("Increase", PERCENTAGE)
                    .says("Your cover grows by {v} for a year without a claim, up to a ceiling.")
                    .saysWithoutValue("Your cover grows when you do not claim.")
                    .check("See what happens to the bonus after a claim."),
            // ------------------------------------------------------------------ waiting periods
            rule("initial-waiting", WAITING_PERIOD, "First days of the policy")
                    .when("\\b(?:first|initial|within)\\b.*\\b(?:policy|cover|inception|commencement)\\b")
                    .onlyUnder("(?:initial|first|30|thirty).{0,20}waiting|excl\\s*-?\\s*0?3\\b")
                    .needsValue("Waiting period", PERIOD)
                    .says("Illnesses that need treatment in the first {v} of cover are not paid for. Accidents are "
                            + "usually treated differently, so read the exception.")
                    .limitation(NO_ADVICE_ON_CLAIMS),
            rule("pre-existing-waiting", WAITING_PERIOD, "Conditions you already had")
                    .when("\\bpre-?existing\\b.*\\b(?:excluded|not (?:be )?(?:covered|payable|liable)|until|expiry|after)\\b"
                            + "|\\b(?:excluded|not (?:be )?covered|until|expiry)\\b.*\\bpre-?existing\\b")
                    .needsValue("Waiting period", PERIOD).under("pre-?existing|waiting|excl\\s*-?\\s*0?1\\b")
                    .says("Costs linked to a condition you had before the policy began are not paid until you have been "
                            + "covered without a break for {v}.")
                    .check("Compare your medical history with the policy's definition of a pre-existing disease.")
                    .check("If you increased your sum insured later, see whether the wait starts again for the increase.")
                    .limitation(NO_ADVICE_ON_CLAIMS),
            rule("specific-waiting", WAITING_PERIOD, "Listed illnesses and operations")
                    .when("\\b(?:listed|specified|specific|following|named)\\b.*\\b(?:excluded|not (?:be )?covered|until|expiry)\\b"
                            + "|\\b(?:excluded|until|expiry)\\b.*\\b(?:listed|specified|following)\\b")
                    .onlyUnder("speci(?:fic|fied).{0,40}(?:disease|illness|procedure|waiting|ailment)|excl\\s*-?\\s*0?2\\b")
                    .needsValue("Waiting period", PERIOD).withWhatFollows()
                    .says("Certain named conditions are not paid for until you have been covered for {v}, even if you "
                            + "never had them before.")
                    .check("Look for your planned treatment in the list.")
                    .limitation(NO_ADVICE_ON_CLAIMS),
            rule("maternity-waiting", WAITING_PERIOD, "Maternity cover starts later")
                    .when("\\b(?:maternity|childbirth|delivery|pregnancy)\\b").onlyUnder("maternity|waiting")
                    .unless("\\bexcluded\\b(?!.*\\buntil\\b)|excl\\s*-?\\s*18")
                    .needsValue("Waiting period", PERIOD)
                    .says("Costs of pregnancy and birth are paid only after {v} of cover."),
            // ------------------------------------------------------------------ limits
            rule("room-rent", FINANCIAL_LIMIT, "Limit on the hospital room")
                    .when("\\b(?:room rent|room charges|boarding)\\b.*(?:\\bup ?to\\b|\\blimit|\\bmaximum|\\bsubject to\\b"
                            + "|\\bper day\\b|\\bnot exceed)")
                    .unless("\\bproportion").under("room|limit")
                    .needsValue("Room limit", LIMIT)
                    .says("The room is paid for only up to {v} a day. A costlier room can also reduce what is paid for "
                            + "the rest of the bill if the policy has a proportionate deduction.")
                    .check("Work out the limit in rupees from the sum insured in your schedule.")
                    .check("Ask the hospital for its room rates before admission."),
            rule("icu", FINANCIAL_LIMIT, "Limit on intensive care")
                    .when("\\b(?:intensive care|ICU|ICCU)\\b.*(?:\\bup ?to\\b|\\blimit|\\bmaximum|\\bper day\\b|\\bnot exceed)")
                    .needsValue("Intensive care limit", LIMIT)
                    .says("Intensive care is paid for only up to {v} a day."),
            rule("proportionate-deduction", FINANCIAL_LIMIT, "A costlier room reduces other costs too")
                    .when("\\b(?:proportionate(?:ly)?|same proportion|in proportion)\\b")
                    .unless("\\b(?:premium|refund)\\b").under("proportion|room|limit")
                    .says("If your room costs more than the limit, other parts of the bill are cut in the same ratio, not "
                            + "just the room.")
                    .check("Find out which charges are reduced and which are not."),
            rule("co-payment", FINANCIAL_LIMIT, "Your share of each claim")
                    .when("\\bco-?pay(?:ment)?\\b").unless("\\b(?:no|without|nil|waive[rd]?)\\b.{0,20}\\bco-?pay")
                    .needsValue("Your share", PERCENTAGE).under("co-?pay")
                    .says("You pay {v} of an accepted claim yourself, where this clause applies.")
                    .check("See whether it depends on age, city, hospital or illness."),
            rule("deductible", FINANCIAL_LIMIT, "Amount you pay before the policy does")
                    .when("\\bdeductible\\b").needsValue("Deductible", LIMIT)
                    .says("The policy starts paying only above {v}."),
            rule("reasonable-customary", AMBIGUITY, "“Reasonable and customary” charges")
                    .when("\\breasonable (?:and|&) customary\\b")
                    .says("The insurer may pay less than the hospital billed if it considers the charge higher than usual. "
                            + "The wording does not give a figure.")
                    .check("Ask how the usual charge is worked out, and for the figure used."),
            // ------------------------------------------------------------------ definitions
            rule("pre-existing-definition", DEFINITION, "What counts as a condition you already had")
                    .inDefinitions().when("\\bpre-?existing (?:disease|condition)").unless("\\bwaiting period\\b.{0,30}means")
                    .value("Look-back period", PERIOD)
                    .says("This decides which conditions the longer waiting period applies to. It looks back {v}.")
                    .saysWithoutValue("This decides which conditions the longer waiting period applies to.")
                    .check("Medical advice alone, without a diagnosis, may be enough under some definitions."),
            rule("hospital-definition", DEFINITION, "What counts as a hospital")
                    .inDefinitions().when("^(?:[\\d.]+[.)]?\\s+)?[\"“]?Hospital[\"”]?\\s+(?:\\([^)]*\\)\\s*)?(?:means|refers|shall)")
                    .says("Treatment somewhere that does not meet this description may not be paid for.")
                    .check("For a small clinic or nursing home, ask whether it meets every condition listed."),
            rule("hospitalisation-definition", DEFINITION, "What counts as being admitted")
                    .inDefinitions().when("^(?:[\\d.]+[.)]?\\s+)?[\"“]?Hospitali[sz]ation[\"”]?\\s")
                    .needsValue("Minimum stay", PERIOD)
                    .says("A stay normally counts only if it lasts at least {v}. Day care procedures are the usual "
                            + "exception."),
            // ------------------------------------------------------------------ duties and time limits
            rule("claim-notice", DEADLINE, "Tell the insurer about a hospital stay")
                    .when("\\b(?:inform(?:ed)?|intimat\\w+|notif\\w+|notice|notified)\\b.*\\b(?:hospitali[sz]ation|admission|admitted|emergency)")
                    .unless("\\b(?:cancel|renew|terminat)").under("claim|notice|notif|intimation")
                    .needsValue("Time limit", PERIOD).everyValue()
                    .says("The insurer must be told within a set time. Times named here: {v}. Planned and emergency stays "
                            + "often differ.")
                    .check("Save the claims phone number and keep a record of when you called."),
            rule("claim-documents", DEADLINE, "Send the claim papers")
                    .when("\\b(?:submi\\w+|furnish|sent|send|provide)\\b.*\\b(?:claim form|document|bills?|discharge)")
                    .unless("\\b(?:proposal|free look|insurer shall settle)").under("claim|document|submission|reimburse")
                    .needsValue("Time limit", PERIOD)
                    .says("For a reimbursement, the papers are due within {v}.")
                    .check("Ask the hospital for the original bills and the discharge summary before you leave."),
            rule("settlement", DEADLINE, "When the insurer should decide")
                    .when("\\b(?:settle|reject|repudiat\\w*|decide)\\b.*\\bclaims?\\b|\\bclaims?\\b.*\\b(?:settled|rejected|repudiated)\\b")
                    .needsValue("Time stated", PERIOD).under("settle|claim")
                    .says("The policy states that a claim is settled or rejected within {v}.")
                    .check("Note the date on which the last paper was handed over."),
            rule("cashless", OBLIGATION, "Cashless treatment needs approval first")
                    .when("\\bcashless\\b.*\\b(?:pre-?authori[sz]\\w*|approv\\w*|network|only)\\b")
                    .under("cashless")
                    .says("The hospital bills the insurer directly only at network hospitals and only with prior approval.")
                    .check("Check the insurer's current network list for the hospital you would use."),
            rule("disclosure", OBLIGATION, "Give complete and correct information")
                    .when("\\b(?:misrepresent\\w*|mis-?description|non-?disclosure)\\b")
                    .under("disclos|misrepresent|fraud")
                    .says("If something important was left out or stated wrongly when the policy was bought, the policy can "
                            + "be treated as void and the premium kept.")
                    .check("Keep a copy of the proposal form and what you declared in it.")
                    .limitation("What counts as important is not settled by this sentence alone."),
            // ------------------------------------------------------------------ renewal and leaving
            rule("free-look", CANCELLATION, "Time to change your mind")
                    .when("\\b(?:free[ -]?look|return (?:it|the policy)|review (?:its|the) terms)\\b")
                    .under("free[ -]?look").needsValue("Free look period", PERIOD)
                    .says("After receiving the policy you have {v} to read it and return it.")
                    .check("Note the date on which you received the policy document."),
            rule("grace", RENEWAL, "Extra days to pay the renewal premium")
                    .when("\\bgrace period\\b").needsValue("Grace period", PERIOD).under("grace|renew")
                    .says("A late renewal premium is accepted for {v} after the due date.")
                    .check("See whether you are covered during those days."),
            rule("break-in-cover", RENEWAL, "What a gap in payment costs you")
                    .when("\\b(?:terminate|lapse|waiting periods?|continuity)\\b.*\\b(?:afresh|again|anew|lost|new policy|terminate)\\b")
                    .under("grace|renew")
                    .says("If the premium is not paid in time, the policy ends and waiting periods you had already served "
                            + "can start again."),
            rule("cancellation", CANCELLATION, "Cancelling the policy")
                    .when("\\b(?:policyholder|you|insured(?: person)?)\\b.*\\bcancel\\b").under("cancel")
                    .value("Notice", PERIOD)
                    .says("You can end the policy early by giving notice of {v}. What is refunded depends on the clause.")
                    .saysWithoutValue("You can end the policy early. What is refunded depends on the clause.")
                    .check("See whether a claim in the same year removes the refund."),
            rule("moratorium", RENEWAL, "After this long, the insurer can object less")
                    .when("\\b(?:moratorium|no look[ -]?back|not be contestable)\\b").needsValue("Continuous cover", PERIOD)
                    .under("moratorium")
                    .says("After {v} of unbroken cover, the policy says it will not be contested except on the grounds it "
                            + "names."),
            rule("portability", RENEWAL, "Moving to another insurer")
                    .when("\\bport(?:ed|ing|ability)?\\b.*\\b(?:insurer|company|policy)\\b").under("portab")
                    .value("Apply before", PERIOD)
                    .says("You can move the policy to another insurer. The period named is {v}.")
                    .saysWithoutValue("You can move the policy to another insurer on the stated conditions."),
            // ------------------------------------------------------------------ complaints
            rule("grievance", DISPUTE, "How to complain")
                    .when("\\b(?:grievance|complain(?:t|ts)?)\\b").under("grievance|complain|redress")
                    .says("Where a complaint goes first, according to the policy.")
                    .check("Put the complaint in writing and keep the reference number."),
            rule("ombudsman", DISPUTE, "Insurance Ombudsman")
                    .when("\\bombudsman\\b").under("grievance|complain|ombudsman")
                    .says("The policy names the Insurance Ombudsman as a further step if you are not satisfied.")
                    .limitation("Which ombudsman office applies, and by when to approach it, is not established here."),
            rule("jurisdiction", DISPUTE, "Which courts and law apply")
                    .when("\\b(?:courts?|law)\\b.*\\b(?:india|indian)\\b|\\b(?:india|indian)\\b.*\\b(?:courts?|law)\\b")
                    .says("The policy says which courts and which law decide a dispute."),
            // ------------------------------------------------------------------ wording
            rule("discretion", AMBIGUITY, "The insurer decides")
                    .when("\\b(?:sole|absolute|own) discretion\\b|\\bin the opinion of the (?:company|insurer)\\b")
                    .unless("\\breasonable (?:and|&) customary\\b")
                    .says("This leaves a decision to the insurer without saying how it will be made.")
                    .check("Ask the insurer to state in writing how it uses this discretion."));

    private HealthRules() {
    }
}
