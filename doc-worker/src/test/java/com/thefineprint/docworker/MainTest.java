package com.thefineprint.docworker;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MainTest {

    private static byte[] sample(String name) throws IOException {
        return Files.readAllBytes(Path.of(System.getProperty("fineprint.samples"), name));
    }

    private static List<String> extract(byte[] pdf, String... options) throws IOException {
        String[] args = new String[options.length + 1];
        args[0] = "extract";
        System.arraycopy(options, 0, args, 1, options.length);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Main.run(args, pdf, out);
        return out.toString(StandardCharsets.UTF_8).lines().toList();
    }

    @Test
    void reportsEveryPageWithItsWordsAndAnEndMarker() throws IOException {
        List<String> lines = extract(sample("health-policy.pdf"));
        int pages = lines.size() - 2;
        assertThat(pages).isGreaterThan(3);
        assertThat(lines.getFirst()).isEqualTo("{\"type\":\"document\",\"pages\":" + pages + "}");
        assertThat(lines.get(1)).contains("\"number\":1", "\"source\":\"TEXT_LAYER\"", "[\"Aarogya\",");
        assertThat(lines.getLast()).isEqualTo("{\"type\":\"end\"}");
    }

    @Test
    void keepsDevanagariWordsWholeAndApart() throws IOException {
        assertThat(extract(sample("health-policy-hindi.pdf")).get(1)).contains("[\"स्वास्थ्य\",", "[\"बीमा\",",
                "[\"पॉलिसी\",", "[\"छत्तीस\",", "[\"होंगे।\",");
    }

    @ParameterizedTest
    @CsvSource({"encrypted.pdf,ENCRYPTED", "damaged.pdf,MALFORMED"})
    void namesTheReasonWhenAFileCannotBeRead(String file, String code) throws IOException {
        assertThat(extract(sample(file))).containsExactly("{\"type\":\"error\",\"code\":\"" + code + "\"}");
    }

    @Test
    void refusesBytesThatOnlyClaimToBeAPdf() throws IOException {
        byte[] fake = "%PDF-1.7\nthis is not a document".getBytes(StandardCharsets.US_ASCII);
        assertThat(extract(fake)).containsExactly("{\"type\":\"error\",\"code\":\"MALFORMED\"}");
    }

    @Test
    void enforcesPageAndTextLimits() throws IOException {
        assertThat(extract(sample("health-policy.pdf"), "--max-pages", "2"))
                .containsExactly("{\"type\":\"error\",\"code\":\"TOO_MANY_PAGES\"}");
        assertThat(extract(sample("health-policy.pdf"), "--max-characters", "100").getLast())
                .isEqualTo("{\"type\":\"error\",\"code\":\"TOO_MUCH_TEXT\"}");
    }

    @Test
    void tellsAScannedPageFromABlankOne() throws IOException {
        assertThat(extract(sample("scanned-policy.pdf")).get(1)).contains("\"source\":\"NONE\",\"images\":true");
        assertThat(extract(sample("blank.pdf")).get(1)).contains("\"source\":\"NONE\",\"images\":false");
    }

    @Test
    void rendersTheRequestedPages() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Main.run(new String[] {"render", "--from", "2", "--to", "3", "--dpi", "72"}, sample("health-policy.pdf"), out);
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(out.toByteArray()))) {
            for (int page = 2; page <= 3; page++) {
                assertThat(in.readInt()).isEqualTo(page);
                BufferedImage image = ImageIO.read(new ByteArrayInputStream(in.readNBytes(in.readInt())));
                assertThat(image.getWidth()).isBetween(590, 600);
            }
            assertThat(in.available()).isZero();
        }
    }

    @Test
    void readsRecogniserOutput() {
        List<Word> words = Ocr.parse(List.of(
                "level\tpage_num\tblock_num\tpar_num\tline_num\tword_num\tleft\ttop\twidth\theight\tconf\ttext",
                "4\t1\t1\t1\t1\t0\t0\t0\t10\t10\t-1\t",
                "5\t1\t1\t1\t1\t1\t100\t200\t50\t20\t96.5\tRoom",
                "5\t1\t1\t1\t1\t2\t160\t200\t50\t20\t41\tRent",
                "5\t1\t1\t1\t2\t1\t100\t240\t50\t20\t90\tकमरा"), 0.24f);
        assertThat(words).extracting(Word::text).containsExactly("Room", "Rent", "कमरा");
        assertThat(words).extracting(Word::breakBefore).containsExactly(2, 0, 1);
        assertThat(words.get(1).confidence()).isEqualTo(0.41f);
        assertThat(words.getFirst().x0()).isEqualTo(24f);
    }

    @Test
    void escapesTextSoThatADocumentCannotForgeAResult() {
        StringBuilder out = new StringBuilder();
        JsonLine.quote(out, "\"]}\n{\"type\":\"end\"}\\\uD800");
        assertThat(out.toString()).isEqualTo("\"\\\"]}\\u000a{\\\"type\\\":\\\"end\\\"}\\\\\uFFFD\"");
    }
}
