# Supported documents and known limits

## What is read

| Document | Text, search, figures, quotation check | Explained findings | How it was tested |
|---|---|---|---|
| Health insurance policy, India, English, PDF with text | Yes | Yes | Specimens written for this project |
| Other PDF with text (rental agreement, loan, any contract) | Yes | No; the application says so | One synthetic rental agreement |
| PDF with Hindi text | Yes | No | One synthetic policy |
| Other Indian languages | Text is shown; not tested | No | Not tested |
| Scan or photo inside a PDF | With Tesseract (in the container) | English health policy only | One clean synthetic scan each in English and Hindi |
| Scan, without Tesseract | No; the page is listed as unread | No | Yes |
| PDF with a password | Refused, with the reason | | Yes |
| Damaged, empty, or not really a PDF | Refused, with the reason | | Yes |
| Word files, pictures, web pages | Not accepted | | |

Limits by default: 15 MB, 150 pages, one million characters, 20 recognised pages, three documents at a time.

## What the findings cover

Thirty-five rules for a health policy: what is covered; waiting periods; room, intensive-care and treatment limits;
proportionate deduction; co-payment and deductible; claim deadlines; cashless approval; disclosure; free look, grace
period, renewal, moratorium, portability and cancellation; complaints; important definitions; and vague wording.
Exclusions are recognised by subject, and terms used like definitions but never defined are listed.

## Known limits

**The readings**

- They have been checked only against wording written for this project. **How often they are right on real policies is
  not known.** Real wordings vary more, so expect missed and sometimes wrong findings.
- A rule can miss a provision worded in an unusual way. A missing finding proves nothing.
- Findings describe a kind of clause. They do not weigh clauses against each other, know the law, know your schedule, or
  tell whether a claim will be paid.
- No regulation is quoted, because none has been verified against an official source for this purpose.
- "Matches the document word for word" is about the text in the PDF. A PDF can carry hidden text that differs from what
  is printed; compare with the page picture when something matters.

**The text**

- Tables are read as lines of text. The link between a cell and its column can be lost.
- Unusual layouts, such as three columns or text around figures, can be read in the wrong order.
- Recognised text contains mistakes even on clean scans, for example the letter o for the digit 0. **Hindi scans are not
  reliable:** on our clean one-page sample, "महीने की" (months) came out as meaningless Latin letters, which loses the
  length of a waiting period. Passages from it are
  marked, and doubtful ones say so. Handwriting, photos at an angle and poor copies have not been tested.

**The service**

- One instance only. A restart erases open documents.
- Screen readers, Firefox and Safari have not been tried. The interface is in English.
- The optional language model has been tested against a stand-in, never against a real provider.
