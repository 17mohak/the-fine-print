package com.thefineprint.platform.domains.insurance;

import java.util.List;
import java.util.regex.Pattern;

/** Things health policies commonly refuse to pay for, recognised by their usual wording. */
record ExclusionTopic(String id, String title, Pattern words, String explanation) {

    private static ExclusionTopic topic(String id, String title, String words, String explanation) {
        return new ExclusionTopic(id, title, Rule.words(words), explanation);
    }

    static final List<ExclusionTopic> ALL = List.of(
            topic("investigation", "Admission only for tests",
                    "investigation (?:and|&) evaluation|primarily for diagnostics|diagnostics? and evaluation",
                    "A stay whose main purpose is tests or observation is not paid for."),
            topic("rest-cure", "Rest, rehabilitation and respite care", "rest cure|rehabilitation|respite care",
                    "Bed rest, custodial or nursing care without active treatment is not paid for."),
            topic("obesity", "Weight-loss surgery", "obesity|weight control|bariatric",
                    "Treatment for weight is not paid for."),
            topic("gender", "Change-of-gender treatment", "change[- ]of[- ]gender",
                    "Treatment to change the body's characteristics to those of another sex is not paid for."),
            topic("cosmetic", "Cosmetic or plastic surgery", "cosmetic|plastic surgery",
                    "Surgery to change appearance is not paid for."),
            topic("sports", "Hazardous or adventure sports", "hazardous|adventure sports?",
                    "Injuries from the sports or activities described are not paid for."),
            topic("breach-of-law", "Injuries while breaking the law", "breach of law|criminal intent",
                    "Treatment that follows from committing a crime is not paid for."),
            topic("excluded-providers", "Hospitals the insurer has excluded", "excluded providers?|specifically excluded by",
                    "Bills from hospitals or doctors on the insurer's excluded list are not paid."),
            topic("alcohol", "Alcohol and substance use", "alcoholism|substance abuse|drug.{0,12}abuse",
                    "Treatment for alcohol, drug or similar dependence and its consequences is not paid for."),
            topic("spas", "Spas and nature-cure clinics", "health hydros?|nature cure|\\bspas?\\b",
                    "Stays at spas, nature-cure clinics and similar places are not paid for."),
            topic("supplements", "Supplements without a prescription", "dietary supplements?",
                    "Vitamins, minerals and similar items are not paid for unless prescribed as part of treatment."),
            topic("refractive", "Eyesight correction", "refractive error",
                    "Correcting eyesight is not paid for below the stated degree."),
            topic("unproven", "Unproven treatments", "unproven treatments?|experimental",
                    "Treatment without established medical evidence, as the policy describes it, is not paid for."),
            topic("infertility", "Infertility and sterilisation", "infertility|sterility|sterili[sz]ation",
                    "Fertility treatment, contraception and sterilisation are not paid for."),
            topic("maternity", "Pregnancy and birth", "maternity|childbirth|traceable to pregnancy",
                    "Costs of pregnancy and birth are not paid for."),
            topic("non-medical", "Non-medical items on the bill", "non-?medical (?:items|expenses)|personal comfort",
                    "Items such as toiletries, and others the policy lists, stay on your bill."),
            topic("outside-india", "Treatment outside India", "outside (?:the )?(?:geographical limits of )?india",
                    "Treatment abroad is not paid for."),
            topic("war", "War and nuclear events", "\\bwar\\b|nuclear|radioactive",
                    "Injury or illness caused by war or nuclear events is not paid for."),
            topic("self-injury", "Self-inflicted injury", "self[- ]inflicted|suicide",
                    "Injuries a person causes to themselves, as described, are not paid for."),
            topic("outpatient", "Out-patient treatment", "out-?patient",
                    "Consultations and treatment without admission are not paid for."),
            topic("dental", "Dental treatment", "\\bdental\\b",
                    "Dental treatment is not paid for."),
            topic("devices", "Glasses, hearing aids and other devices", "spectacles|hearing aids?|contact lens",
                    "The devices named are not paid for."));
}
