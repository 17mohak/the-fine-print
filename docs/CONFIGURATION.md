# Configuration

Every setting has a default that suits one person on one computer. Set them as environment variables: `fineprint.uploads.max-pages`
becomes `FINEPRINT_UPLOADS_MAX_PAGES`. The container reads them from `ops/deploy/.env`
([example](../ops/deploy/.env.example)).

| Variable | Default | Meaning |
|---|---|---|
| `SERVER_PORT` | `8080` | Port |
| `SERVER_ADDRESS` | `127.0.0.1` | Who can connect. The container sets `0.0.0.0` |
| `SERVER_FORWARD_HEADERS_STRATEGY` | none | `native` behind a proxy, so that limits count visitors and not the proxy. **Never without a proxy** |
| `FINEPRINT_SECURE_COOKIES` | `false` | Must be `true` whenever people connect over https |
| `FINEPRINT_COOKIE_NAME` | empty | Only for a host that passes on one cookie name, such as `__session` on Firebase Hosting |
| `FINEPRINT_PUBLIC_ADDRESS` | empty | `https://name`, when a host in front changes the `Host` header. Only pages from this address may then change anything |
| `FINEPRINT_HOSTED_BY` | empty | Who runs the computers; shown where people add a file |
| `FINEPRINT_UPLOADS_MAX_FILE_SIZE` | `15MB` | Largest file |
| `FINEPRINT_UPLOADS_MAX_PAGES` | `150` | |
| `FINEPRINT_UPLOADS_MAX_CHARACTERS` | `1000000` | |
| `FINEPRINT_UPLOADS_CONCURRENT` | `6` | Files received at the same moment |
| `FINEPRINT_UPLOADS_TIME_LIMIT` | `90s` | For receiving one file |
| `FINEPRINT_WORKSPACES_MAX_DOCUMENTS` | `3` | Per visitor |
| `FINEPRINT_WORKSPACES_MAX_TOTAL_SIZE` | `400MB` | Memory for all documents; keep it below half of the Java heap |
| `FINEPRINT_WORKSPACES_IDLE_TIME` | `30m` | Erase after this long without use |
| `FINEPRINT_WORKSPACES_MAXIMUM_TIME` | `2h` | Erase after this long in any case |
| `FINEPRINT_WORKER_LIBRARIES` | build folder | Folder with the document worker's JAR files |
| `FINEPRINT_WORKER_HEAP_MEGABYTES` | `384` | Memory of one worker |
| `FINEPRINT_WORKER_CONCURRENCY` | `2` | PDFs opened at the same moment |
| `FINEPRINT_WORKER_QUEUE` | `20` | Jobs that may wait |
| `FINEPRINT_WORKER_EXTRACT_TIMEOUT` | `60s` | |
| `FINEPRINT_WORKER_RENDER_TIMEOUT` | `45s` | |
| `FINEPRINT_WORKER_PAGE_IMAGE_DPI` | `110` | Sharpness of page pictures |
| `FINEPRINT_OCR_EXECUTABLE` | empty | Path of Tesseract. Empty: scans are listed as unread |
| `FINEPRINT_OCR_LANGUAGES` | `eng+hin` | Installed language data to use |
| `FINEPRINT_OCR_MAX_PAGES` | `20` | Per document |
| `FINEPRINT_OCR_TIME_LIMIT` | `45s` | Per document |
| `FINEPRINT_REQUESTS_PER_MINUTE` | `600` | Per visitor address |
| `FINEPRINT_REQUESTS_UPLOADS_PER_TEN_MINUTES` | `30` | Per visitor address |
| `FINEPRINT_REQUESTS_ADDRESS_HEADER` | empty | Header with the visitor's address. **Only behind a host that always sets it** |

If you change the times or limits, the introduction page still states 30 minutes and two hours; edit `web/index.html` too.

## Optional language model

| Variable | Meaning |
|---|---|
| `FINEPRINT_MODEL_ENDPOINT` | Full address of a chat-completions endpoint. Empty switches the feature off |
| `FINEPRINT_MODEL_API_KEY` | Credential. Only from the environment or a secret store; it is kept out of logs |
| `FINEPRINT_MODEL_NAME` | Model to ask for |
| `FINEPRINT_MODEL_PROVIDER` | Name shown to the reader before they agree |
| `FINEPRINT_MODEL_TIMEOUT` | `60s` |
| `FINEPRINT_MODEL_MAX_DOCUMENT_CHARACTERS` | `60000`; longer documents are not sent |
| `FINEPRINT_MODEL_MAX_OUTPUT_TOKENS` | `4000` |

Before switching it on: read the provider's terms on retention and training, decide in which country documents may be
processed, and expect a cost for each review. A health policy is personal data. In the container it also needs
`compose.model.yaml`, which gives the application a way out to the internet.
