# Privacy and security of this release

What the software does today. The longer-term design for a service that *keeps* documents is a different document:
[SECURITY_AND_PRIVACY](architecture/SECURITY_AND_PRIVACY.md).

> **No independent security review has been done**, and no legal or privacy review for India. The public site is an early
> version and says so.

## What happens to a document

| Question | Answer |
|---|---|
| Where is it kept? | In the memory of the running service. The service writes it to no disk, database or temporary file |
| For how long? | Until you remove it, end the session, or 30 minutes pass without use. Two hours at most. A restart erases everything |
| Who can open it? | Only the browser that added it, through a random 256-bit cookie. The service keeps only a hash of it |
| Is it sent to anyone? | No. If the operator has connected a language model, the reader is asked for each document, and is told who the provider is |
| Whose computers? | The public site runs on Google Cloud in Mumbai. Files travel through Google's network and are held in the memory of a machine there |
| What is logged? | Stage, size in pages, duration, and a request number. No content, no file names, no addresses, no document numbers |
| Analytics, tracking | None. One cookie, needed for the above |

Erasing removes the service's references at once; the memory is reused later by the Java runtime. Page pictures are sent
with instructions not to store them. A report you download is yours to look after.

## Threats and what is in place

| Threat | In place |
|---|---|
| A PDF that attacks its reader | PDFs are opened only in a separate process per job, with limits on memory, time and output, an empty environment, and a checked answer. In the container it is also read-only, without privileges and without a way out to the internet |
| Reading another visitor's document | Every access names the workspace. A document of someone else answers like one that does not exist |
| Text in a document that acts as code | Document text reaches the page only as text. The content policy allows no inline script or style and no other host |
| Requests from another site | SameSite=Strict cookie, a required header, and a check of the origin |
| Exhaustion | Limits on file size, pages, characters, simultaneous uploads and jobs, total memory, connections, and requests per address |
| Instructions hidden in a document for the model | Off by default. Its answer is only a proposal: fixed structure, and the quotation must be found in the document |
| Vulnerable dependencies | Locked versions with checksums; OSV scan and secret scan on every change |

## Known weaknesses

- The worker runs as the same user as the application. Outside the container it is not cut off from the network or files.
- Limits per address treat people behind one shared connection as one. One client can occupy the six upload places for up
  to 90 seconds at a time.
- The packages inside the container image are pinned by the base image's digest but are not scanned for vulnerabilities.
- There is no web application firewall, alerting or intrusion detection.

Please report a vulnerability as described in [SECURITY.md](../SECURITY.md).
