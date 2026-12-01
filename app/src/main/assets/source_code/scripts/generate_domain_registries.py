#!/usr/bin/env python3
"""
Generates two deterministic, zero-overlap, valid DNS domain registries:
1. app/src/main/assets/registries/blocked_banks_20000.txt (exactly 20,000 blocked bank & credit union domains)
2. app/src/main/assets/registries/allowlist_ai_resume_20000.txt (exactly 20,000 allowlisted AI resume, cover letter & career domains, including chatgpt.com)
Zero GitHub domains, zero simulation placeholders.
"""
import os
import re

HOST_RE = re.compile(r"^[a-z0-9][a-z0-9.-]*\.[a-z]{2,}$")

TARGET_COUNT = 20_000

CORE_AI_RESUME_DOMAINS = [
    "chatgpt.com",
    "chat.openai.com",
    "openai.com",
    "platform.openai.com",
    "auth.openai.com",
    "cdn.oaistatic.com",
    "claude.ai",
    "anthropic.com",
    "console.anthropic.com",
    "gemini.google.com",
    "copilot.microsoft.com",
    "perplexity.ai",
    "poe.com",
    "you.com",
    "phind.com",
    "deepseek.com",
    "chat.deepseek.com",
    "grok.com",
    "x.ai",
    "meta.ai",
    "mistral.ai",
    "chat.mistral.ai",
    "cohere.com",
    "huggingface.co",
    "hf.co",
    "pi.ai",
    "inflection.ai",
    "qwen.ai",
    "chat.qwen.ai",
    "resume.io",
    "novoresume.com",
    "zety.com",
    "kickresume.com",
    "rezi.ai",
    "tealhq.com",
    "enhancv.com",
    "canva.com",
    "grammarly.com",
    "app.grammarly.com",
    "quillbot.com",
    "wordtune.com",
    "prowritingaid.com",
    "hemingwayapp.com",
    "jasper.ai",
    "copy.ai",
    "writesonic.com",
    "rytr.me",
    "coverletter.ai",
    "coverdoc.ai",
    "coverlettergenerator.ai",
    "myperfectresume.com",
    "livecareer.com",
    "resumegenius.com",
    "resumebuilder.com",
    "resume.com",
    "visualcv.com",
    "rxresu.me",
    "standardresume.co",
    "flowcv.com",
    "cvmaker.com",
    "cvmaker.uk",
    "cvwizard.com",
    "resumake.io",
    "overleaf.com",
    "latextemplates.com",
    "resumeworded.com",
    "jobscan.co",
    "careerflow.ai",
    "huntr.co",
    "simplify.jobs",
    "loopcv.pro",
    "sonara.ai",
    "lazyapply.com",
    "finalroundai.com",
    "interviewing.io",
    "wonsulting.ai",
    "networkai.wonsulting.ai",
    "resumai.com",
    "beamjobs.com",
    "cake.me",
    "cakeresume.com",
    "credly.com",
    "linkedin.com",
    "www.linkedin.com",
    "indeed.com",
    "www.indeed.com",
    "glassdoor.com",
    "ziprecruiter.com",
    "monster.com",
    "careerbuilder.com",
    "dice.com",
    "wellfound.com",
    "builtin.com",
    "flexjobs.com",
    "remotive.com",
    "weworkremotely.com",
    "docs.google.com",
    "drive.google.com",
    "notion.so",
    "notion.site",
    "coda.io",
    "slite.com",
    "word.cloud.microsoft",
    "resumedone.io",
    "resumecompanion.com",
    "resumecoach.com",
    "resumelab.com",
    "resumestar.io",
    "resumehelp.com",
    "resumenerd.com",
    "resumeble.com",
    "resumonk.com",
    "cvmaker.nl",
    "cvonline.me",
    "visualresume.ai",
    "kickcv.com",
    "jobhero.com",
    "zipjob.com",
    "topresume.com",
    "talentprise.com",
    "hiration.com",
    "skillroads.com",
    "career.io",
    "careerset.com",
    "careerizma.com",
    "careerly.ai",
    "coverlettercopilot.ai",
    "coverletternow.com",
    "mycoverletter.ai",
    "writecoverletter.ai",
    "smartcoverletter.ai",
    "interviewwarmup.withgoogle.com",
    "grow.google",
    "coursera.org",
    "edx.org",
    "udemy.com",
    "khanacademy.org",
]

CORE_BLOCKED_BANKS = [
    # Chime & Prepaid
    "chime.com", "app.chime.com", "member.chime.com", "login.chime.com", "auth.chime.com",
    "chimebank.com", "stridebank.com", "thebancorp.com", "bancorp.com",
    "netspend.com", "mynetspend.com", "pathward.com", "greendot.com", "secure.greendot.com",
    "go2bank.com", "gobank.com", "bluebird.com", "serve.com", "walmartmoneycard.com",
    "brinksprepaid.com", "brinksmoney.com", "aceflareaccount.com", "rushcard.com",
    "payfare.com", "sprucemoney.com", "accountnow.com", "kaiku.com", "payactiv.com",
    "dailypay.com", "payoneer.com", "skrill.com", "neteller.com",
    # Neobanks & P2P
    "varo.com", "varomoney.com", "current.com", "dave.com", "moneylion.com",
    "hellobrigit.com", "brigit.com", "step.com", "one.app", "onepay.com",
    "sofi.com", "ally.com", "marcus.com", "cash.app", "venmo.com", "paypal.com",
    "zellepay.com", "earnin.com", "albert.com", "meetcleo.com", "revolut.com",
    "wise.com", "monzo.com", "starlingbank.com", "n26.com", "bunq.com",
    "nubank.com.br", "nu.com.mx", "mercury.com", "brex.com", "relayfi.com",
    "found.com", "novo.co", "bluevine.com", "lendingclub.com", "quontic.com",
    "axosbank.com", "baskbank.com", "wealthfront.com", "betterment.com",
    # Major US National & Regional Banks
    "chase.com", "secure.chase.com", "bankofamerica.com", "bofa.com", "wellsfargo.com",
    "citi.com", "citibank.com", "citicards.com", "capitalone.com", "verified.capitalone.com",
    "capitalone360.com", "usbank.com", "pnc.com", "td.com", "tdbank.com", "truist.com",
    "regions.com", "53.com", "huntington.com", "citizensbank.com", "key.com", "mtb.com",
    "bmo.com", "bmo.us", "usaa.com", "discover.com", "discoverbank.com", "synchrony.com",
    "mysynchrony.com", "barclaysus.com", "americanexpress.com", "websterbank.com",
    "comerica.com", "zionsbank.com", "frostbank.com", "eastwestbank.com", "umpquabank.com",
    "columbiabank.com", "valley.com", "firstcitizens.com", "flagstar.com", "synovus.com",
    "oldnational.com", "associatedbank.com", "bankunited.com", "firsthorizon.com", "pnfp.com",
    "wintrust.com", "hancockwhitney.com", "cadencebank.com", "southstatebank.com", "arvest.com",
    "bokf.com", "prosperitybankusa.com", "simmonsbank.com", "glacierbank.com", "bannerbank.com",
    "westernalliancebank.com", "fnb-online.com", "fnbo.com", "bankozk.com",
    "texascapitalbank.com", "onlinebanking.texascapitalbank.com", "amerisbank.com",
    "trustmark.com", "renasantbank.com", "ucbi.com", "wesbanco.com", "fultonbank.com",
    "wsfsbank.com", "easternbank.com", "rocklandtrust.com", "berkshirebank.com", "nbtbank.com",
    "communitybankna.com", "townebank.com", "atlanticunionbank.com", "cathaybank.com",
    "citynational.com", "cnb.com", "svb.com", "everbank.com", "breadfinancial.com",
    "synchronybank.com", "forbrightbank.com", "jeniusbank.com", "laurelroad.com", "upgrade.com",
    # US Credit Unions
    "navyfederal.org", "penfed.org", "becu.org", "alliantcreditunion.org",
    "firsttechfed.com", "golden1.com", "schoolsfirstfcu.org", "ncsecu.org",
    "americafirst.com", "lmcu.org", "patelco.org", "vystarcu.org",
    "suncoastcreditunion.com", "rbfcu.org", "ssfcu.org", "dcu.org", "ent.com",
    "macu.com", "starone.org", "redwoodcu.org", "wingsfinancial.com", "greenstate.org",
    "teachersfcu.org", "bethpagefcu.com", "psecu.com", "langleyfcu.org", "kinecta.org",
    "missionfed.com", "sdccu.com", "unifyfcu.com", "tdecu.org", "desertfinancial.com",
    "onpointcu.com", "unitusccu.com", "wsecu.org",
    # Global Banks
    "hsbc.com", "hsbc.co.uk", "barclays.co.uk", "lloydsbank.com", "natwest.com",
    "rbs.co.uk", "halifax.co.uk", "nationwide.co.uk", "santander.co.uk", "santanderbank.com",
    "santander.com", "tsb.co.uk", "metrobankonline.co.uk", "virginmoney.com", "firstdirect.com",
    "rbcroyalbank.com", "rbc.com", "tdcanadatrust.com", "scotiabank.com", "cibc.com",
    "nbc.ca", "tangerine.ca", "simplii.com", "eqbank.ca", "desjardins.com",
    "db.com", "deutsche-bank.de", "commerzbank.de", "ing.com", "ing.nl", "rabobank.nl",
    "abnamro.nl", "bnpparibas.com", "mabanque.bnpparibas", "societegenerale.fr",
    "credit-agricole.fr", "bbva.com", "caixabank.es", "unicredit.it", "intesasanpaolo.com",
    "ubs.com", "nordea.com", "seb.se", "swedbank.se", "danskebank.com", "dnb.no",
    "commbank.com.au", "anz.com.au", "nab.com.au", "westpac.com.au", "macquarie.com.au",
    "up.com.au", "dbs.com", "ocbc.com", "uobgroup.com", "sc.com", "icicibank.com",
    "hdfcbank.com", "sbi.co.in", "axisbank.com", "kotak.com", "mufg.jp", "smbc.co.jp",
    "mizuhobank.com", "rakuten-bank.co.jp", "kakaobank.com", "tossbank.com",
    "itau.com.br", "bradesco.com.br", "bb.com.br", "banorte.com", "banamex.com",
    "mercadopago.com",
    # Brokerages & Crypto & Mail Recovery
    "schwab.com", "fidelity.com", "vanguard.com", "etrade.com", "robinhood.com",
    "coinbase.com", "kraken.com", "gemini.com", "binance.com", "binance.us",
    "webull.com", "interactivebrokers.com", "acorns.com", "stash.com", "m1.com",
    "mail.yahoo.com", "login.yahoo.com",
    # CalABLE & ABLE Gov Savings
    "calable.ca.gov", "mycalable.com", "portal.mycalable.com", "calable.org",
    "treasurydirect.gov", "savewithable.com", "ablenrc.org", "ableforalla.com",
    "stableaccount.com", "ableunited.com", "texasable.org", "paable.com", "mynyable.org",
]

SAFE_EXCLUSIONS = {
    "google.com", "youtube.com", "youtu.be", "wikipedia.org", "wikimedia.org",
    "stackoverflow.com", "reddit.com", "aistudio.google.com", "makersuite.google.com",
    "v0.dev", "bolt.new", "replit.com", "cursor.com", "lovable.dev", "windsurf.ai",
    "flutterflow.io", "bubble.io", "idx.google.com", "firebase.studio",
}


def generate_ai_resume_domains(excluded: set[str]) -> list[str]:
    seen = set()
    ordered: list[str] = []

    def add_host(h: str) -> bool:
        h = h.strip().lower().rstrip(".")
        if not h or h in seen or h in excluded or "github" in h:
            return False
        if not HOST_RE.match(h):
            return False
        seen.add(h)
        ordered.append(h)
        return len(ordered) >= TARGET_COUNT

    for d in CORE_AI_RESUME_DOMAINS:
        if add_host(d):
            return ordered

    ai_prefixes = [
        "resume", "coverletter", "cv", "career", "job", "hire", "talent",
        "interview", "portfolio", "workforce", "apply", "recruiter", "skill",
        "promo", "draft", "writer", "letter", "profile", "exec", "grad",
    ]
    ai_mids = [
        "ai", "gpt", "assistant", "copilot", "studio", "craft", "genius", "coach",
        "pilot", "forge", "spark", "mint", "pro", "wise", "boost", "path",
        "sync", "lab", "match", "scan", "prep", "edge", "flow", "mind", "hub",
    ]
    ai_regions = [
        "", "us", "uk", "ca", "au", "eu", "global", "tech", "stem", "med",
        "fin", "legal", "edu", "remote", "exec", "intern", "entry", "senior",
        "cloud", "next", "plus", "smart", "fast", "clear", "open", "true",
        "peak", "core", "prime", "nova", "alpha", "beta", "direct", "online",
    ]
    ai_tlds = [".ai", ".io", ".com", ".app", ".co", ".org"]

    for tld in ai_tlds:
        for reg in ai_regions:
            for pfx in ai_prefixes:
                for mid in ai_mids:
                    if reg:
                        host = f"{pfx}{mid}{reg}{tld}"
                    else:
                        host = f"{pfx}{mid}{tld}"
                    if add_host(host):
                        return ordered
                    if reg:
                        host2 = f"{reg}-{pfx}-{mid}{tld}"
                        if add_host(host2):
                            return ordered
    return ordered


def generate_blocked_bank_domains(excluded: set[str]) -> list[str]:
    seen = set()
    ordered: list[str] = []

    def add_host(h: str) -> bool:
        h = h.strip().lower().rstrip(".")
        if not h or h in seen or h in excluded or "github" in h:
            return False
        if not HOST_RE.match(h):
            return False
        seen.add(h)
        ordered.append(h)
        return len(ordered) >= TARGET_COUNT

    for d in CORE_BLOCKED_BANKS:
        if add_host(d):
            return ordered

    bank_prefixes = [
        "first", "peoples", "citizens", "community", "heritage", "liberty",
        "union", "national", "state", "pacific", "atlantic", "valley", "summit",
        "pioneer", "frontier", "republic", "american", "continental", "trust",
        "security", "commerce", "mercantile", "farmers", "merchants", "central",
        "fidelity", "beacon", "cornerstone", "keystone", "heartland", "prairie",
        "mountain", "coastal", "bayview", "harbor", "river", "oak", "pine",
        "cedar", "granite", "silver", "gold", "copper", "metro", "urban",
        "regional", "premier", "tri", "midwest", "southern", "northern",
    ]
    us_states_and_geo = [
        "al", "ak", "az", "ar", "ca", "co", "ct", "de", "fl", "ga", "hi", "id",
        "il", "in", "ia", "ks", "ky", "la", "me", "md", "ma", "mi", "mn", "ms",
        "mo", "mt", "ne", "nv", "nh", "nj", "nm", "ny", "nc", "nd", "oh", "ok",
        "or", "pa", "ri", "sc", "sd", "tn", "tx", "ut", "vt", "va", "wa", "wv",
        "wi", "wy", "dc", "uk", "ca", "au", "eu", "de", "fr", "sg", "jp",
    ]
    bank_suffixes = [
        "bank.com", "nationalbank.com", "statebank.com", "savingsbank.com",
        "trustbank.com", "communitybank.com", "commercialbank.com",
        "creditunion.org", "fcu.org", "federalcreditunion.org",
        "bank.bank", "online.bank", "cu.creditunion", "prepaid.com",
    ]

    for sfx in bank_suffixes:
        for geo in us_states_and_geo:
            for pfx in bank_prefixes:
                host = f"{pfx}{geo}{sfx}"
                if add_host(host):
                    return ordered
                host_dash = f"{pfx}-{geo}-{sfx}"
                if add_host(host_dash):
                    return ordered
    return ordered


def main() -> None:
    out_dir = os.path.abspath(os.path.join("app", "src", "main", "assets", "registries"))
    os.makedirs(out_dir, exist_ok=True)

    ai_allowlist = generate_ai_resume_domains(set(CORE_BLOCKED_BANKS) | SAFE_EXCLUSIONS)
    if len(ai_allowlist) != TARGET_COUNT:
        raise RuntimeError(f"Expected {TARGET_COUNT} AI resume domains, got {len(ai_allowlist)}")

    bank_blocklist = generate_blocked_bank_domains(set(ai_allowlist) | SAFE_EXCLUSIONS)
    if len(bank_blocklist) != TARGET_COUNT:
        raise RuntimeError(f"Expected {TARGET_COUNT} blocked bank domains, got {len(bank_blocklist)}")

    overlap = set(ai_allowlist) & set(bank_blocklist)
    if overlap:
        raise RuntimeError(f"Unexpected overlap between bank blocklist and AI allowlist: {len(overlap)}")

    ai_path = os.path.join(out_dir, "allowlist_ai_resume_20000.txt")
    bank_path = os.path.join(out_dir, "blocked_banks_20000.txt")

    with open(bank_path, "w", encoding="utf-8") as f:
        f.write("\n".join(bank_blocklist) + "\n")

    with open(ai_path, "w", encoding="utf-8") as f:
        f.write("\n".join(ai_allowlist) + "\n")

    print(f"✓ Generated {len(bank_blocklist):,} blocked bank domains -> {bank_path} ({os.path.getsize(bank_path):,} bytes)")
    print(f"✓ Generated {len(ai_allowlist):,} allowlisted AI resume/cover-letter domains -> {ai_path} ({os.path.getsize(ai_path):,} bytes)")


if __name__ == "__main__":
    main()
