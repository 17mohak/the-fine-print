# A five-minute tour

Start the application (see the [README](../README.md#run-it)) and open <http://127.0.0.1:8080>. Everything below uses the
built-in sample, a policy invented for this project.

1. **Press "Try a sample policy".** The five pages are read in about a second. The panel says it reads like a health
   insurance policy and lists 44 points.
2. **Open "A costlier room reduces other costs too"** under "Limits and your share of the cost". The black bar is the
   document's own sentence, the red one is our reading. Press **Show in the document**: the sentence is marked where it
   stands. Switch to **Pages** to see it on the printed page, running over from page 3 to page 4.
3. **Look at the note beside it**: "Associated Medical Expenses" is not defined. That term decides which parts of the
   bill are cut, and the document never says what it means.
4. **Open "Can't tell".** Annexure B is mentioned and is not in the file. The sum insured is in a schedule that was not
   added. These are things to ask for.
5. **Open "Check a quote"** and paste: `subject to a co-payment of 10% of the admissible claim amount`. The answer is no.
   Change 10 to 20 and it is yes, word for word.
6. **Search** for `grace period`.
7. **Press "Report"**, then print it or download it.
8. **Press "Remove".** The document is gone; a reload shows an empty page.

To try your own files, use the synthetic ones in [`data/samples/documents`](../data/samples/documents/README.md): a rental
agreement (read, not explained), a policy in Hindi, a scan, a locked and a damaged PDF.
