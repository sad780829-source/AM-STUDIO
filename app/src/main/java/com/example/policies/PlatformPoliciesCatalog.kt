package com.example.policies

import com.example.model.PolicyDocumentSection

object PlatformPoliciesCatalog {
    val allSections: List<PolicyDocumentSection> = listOf(
        PolicyDocumentSection(
            id = "tos",
            title = "1. Terms of Service",
            summary = "Platform usage, account integrity, and lawful creator activity.",
            fullText = "AM STUDIO provides social media, short video reels, music streaming, live streaming, private chat/calling, and creator monetization tools. By creating an account you agree to provide accurate account details, refrain from automated spam, impersonation, or unauthorized scraping, and comply with applicable local and international laws.",
        ),
        PolicyDocumentSection(
            id = "privacy",
            title = "2. Privacy Policy",
            summary = "Supabase Auth, private chat storage, and zero client secret exposure.",
            fullText = "AM STUDIO stores account profiles, posts, music metadata, and private conversations in Supabase PostgreSQL protected by Row Level Security (RLS). Private voice/image/video chat attachments reside in private storage signed strictly for conversation participants. Payment PINs, MPINs, CVVs, and OTPs are never collected or stored.",
        ),
        PolicyDocumentSection(
            id = "community",
            title = "3. Community Guidelines",
            summary = "Zero tolerance for harassment, hate speech, violence, or illegal content.",
            fullText = "Creators and viewers must treat all members with respect. Hate speech, targeted harassment, doxxing, non-consensual intimate content, dangerous challenges, and fraudulent engagement schemes (fake followers, likes, or views) result in content removal and account suspension.",
        ),
        PolicyDocumentSection(
            id = "copyright",
            title = "4. Copyright Policy",
            summary = "DMCA / intellectual property notices and creator ownership.",
            fullText = "Only upload photos, videos, templates, and audio you created or have legal permission to publish. Rights holders may submit copyright takedown notices through the Reporting & Appeals tool below, and creators may file good-faith counter-notices.",
        ),
        PolicyDocumentSection(
            id = "music_licensing",
            title = "5. Music Licensing Policy",
            summary = "Original, Public Domain, or Creative Commons tracks only.",
            fullText = "Every uploaded song requires explicit creator confirmation that the audio is Original, Public Domain, or properly CC-licensed with distribution rights. Copyrighted commercial tracks uploaded without license proof are subject to immediate removal.",
        ),
        PolicyDocumentSection(
            id = "monetization",
            title = "6. Monetization Policy",
            summary = "Eligibility thresholds, genuine engagement, and no guaranteed income.",
            fullText = "Creator monetization requires at least 1,000 genuine followers, 10,000 genuine likes, 3,600 watch-time minutes, account verification, an eligible country, and clean policy standing. AM STUDIO never generates fake engagement and does not guarantee earnings.",
        ),
        PolicyDocumentSection(
            id = "payment",
            title = "7. Payment Policy",
            summary = "Supported Pakistan & international payout rails and KYC verification.",
            fullText = "Verified payouts support JazzCash, Easypaisa, and Pakistani Bank Transfers (IBAN) in Pakistan, and Stripe Connect, PayPal, or International Bank Transfers where legally supported. Payout methods require 18+ age & KYC confirmation and server-side settlement.",
        ),
        PolicyDocumentSection(
            id = "refund",
            title = "8. Refund Policy",
            summary = "Virtual gift reversals, disputes, and failed payout handling.",
            fullText = "Virtual gifts are digital support items processed via verified payment gateways. Confirmed transactions flagged for unauthorized access or billing error may be refunded by administrators, automatically deducting pending creator net balance for reversed transactions.",
        ),
        PolicyDocumentSection(
            id = "live_rules",
            title = "9. Live Streaming Rules",
            summary = "Real-time moderation, recording consent, and viewer safety.",
            fullText = "Live hosts must keep broadcasts compliant with Community and Copyright rules, disclose if stream recording is permitted, and use Host Moderation controls (mute/ban) to keep live chat safe. Moderators may terminate violating live streams immediately.",
        ),
        PolicyDocumentSection(
            id = "creator_safety",
            title = "10. Creator Safety Rules",
            summary = "Blocking, privacy toggles, encrypted calling, and anti-abuse controls.",
            fullText = "Creators can set accounts private, block abusive users (which immediately hides posts, profiles, DMs, and blocks 1-to-1 calls at the database RLS layer), mute conversations, and report unsafe messages, streams, or tracks.",
        ),
        PolicyDocumentSection(
            id = "age",
            title = "11. Age Requirements",
            summary = "13+ for social & music usage; 18+ required for monetization & payouts.",
            fullText = "Users must meet minimum digital consent age (13+ or higher by jurisdiction) to use AM STUDIO. Applying for monetization, sending paid virtual gifts, and linking withdrawal payout methods strictly require 18+ legal age and KYC compliance.",
        ),
        PolicyDocumentSection(
            id = "appeals",
            title = "12. Reporting & Appeals",
            summary = "Transparent review queue and creator appeal submissions.",
            fullText = "Every moderation enforcement, copyright claim, monetization rejection, or payment dispute can be appealed using the form in the Policies & Safety Center. All administrator reviews are recorded in an immutable audit log.",
        ),
    )

    val sections: List<PolicyDocumentSection> get() = allSections
}
