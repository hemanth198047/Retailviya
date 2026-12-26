package com.retailviya;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** End-to-end tests over HTTP against a real PostgreSQL with the restricted application role. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FoundationTest {
    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", () -> env("TEST_DB_URL"));
        r.add("spring.flyway.url", () -> env("TEST_DB_URL"));
        r.add("spring.datasource.password", () -> env("DB_APP_PASSWORD"));
        r.add("spring.flyway.password", () -> env("DB_OWNER_PASSWORD"));
        r.add("app.storage-dir", () -> "build/test-storage");
    }

    private static String env(String name) {
        String value = System.getenv(name);
        if (value == null) {
            throw new IllegalStateException(name + " is not set. Run scripts/test.sh.");
        }
        return value;
    }

    @LocalServerPort
    int port;
    @Autowired
    JdbcClient db;
    private final ObjectMapper json = new ObjectMapper();

    private record Reply(int status, JsonNode body, String text) {
    }

    private class Client {
        private final HttpClient http = HttpClient.newHttpClient();
        private String cookie = "";
        private String bearer;

        Client bearer(String token) {
            bearer = token;
            return this;
        }

        Reply send(String method, String path, String body, String contentType, boolean csrfHeader, byte[] raw) {
            var b = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
            if (contentType != null) b.header("Content-Type", contentType);
            if (csrfHeader) b.header("X-Requested-With", "retailviya");
            if (!cookie.isEmpty()) b.header("Cookie", cookie);
            if (bearer != null) b.header("Authorization", "Bearer " + bearer);
            var publisher = raw != null ? HttpRequest.BodyPublishers.ofByteArray(raw)
                    : body != null ? HttpRequest.BodyPublishers.ofString(body) : HttpRequest.BodyPublishers.noBody();
            try {
                HttpResponse<String> res = http.send(b.method(method, publisher).build(), HttpResponse.BodyHandlers.ofString());
                res.headers().firstValue("set-cookie").ifPresent(c -> cookie = c.split(";", 2)[0]);
                String type = res.headers().firstValue("content-type").orElse("");
                return new Reply(res.statusCode(), type.contains("json") ? json.readTree(res.body()) : null, res.body());
            } catch (IOException | InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }

        Reply get(String path) { return send("GET", path, null, null, false, null); }
        Reply post(String path, String body) { return send("POST", path, body, "application/json", true, null); }
        Reply put(String path, String body) { return send("PUT", path, body, "application/json", true, null); }

        Reply upload(String path, byte[] file) {
            var out = new ByteArrayOutputStream();
            out.writeBytes(("--b\r\nContent-Disposition: form-data; name=\"file\"; filename=\"../../p.jpg\"\r\n"
                    + "Content-Type: image/jpeg\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            out.writeBytes(file);
            out.writeBytes("\r\n--b--\r\n".getBytes(StandardCharsets.UTF_8));
            return send("POST", path, null, "multipart/form-data; boundary=b", true, out.toByteArray());
        }
    }

    private Client owner(String name) {
        Client c = new Client();
        Reply r = c.post("/api/v1/auth/register", """
                {"businessName":"%s","fullName":"Owner","email":"%s@example.test","password":"long-test-password"}
                """.formatted(name, UUID.randomUUID()));
        assertThat(r.status()).isEqualTo(201);
        return c;
    }

    private Client member(Client owner, String role) {
        String email = UUID.randomUUID() + "@example.test";
        assertThat(owner.post("/api/v1/users", """
                {"fullName":"%s","email":"%s","password":"long-test-password","role":"%s"}
                """.formatted(role, email, role)).status()).isEqualTo(201);
        Client c = new Client();
        assertThat(c.post("/api/v1/auth/login",
                "{\"email\":\"%s\",\"password\":\"long-test-password\"}".formatted(email)).status()).isEqualTo(200);
        return c;
    }

    private static String capture(UUID ref, String barcode, String extra) {
        return "{\"clientRef\":\"%s\",\"barcode\":\"%s\"%s}".formatted(ref, barcode, extra);
    }

    private static byte[] jpeg(int w, int h) throws IOException {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB), "jpg", out);
        return out.toByteArray();
    }

    private static String workflow(String action, String id, String reason) {
        return "{\"action\":\"%s\",\"ids\":[\"%s\"],\"reason\":\"%s\"}".formatted(action, id, reason);
    }

    @Test
    void captureToPublishedCatalogue() throws IOException {
        Client owner = owner("Flow Store");
        Client operator = member(owner, "OPERATOR");
        UUID ref = UUID.randomUUID();
        String body = capture(ref, "4006381333931", ",\"sellingPrice\":450,\"mrp\":500,\"quantity\":6");

        Reply first = operator.post("/api/v1/products", body);
        assertThat(first.status()).isEqualTo(201);
        String id = first.body().get("id").asString();
        assertThat(first.body().get("sku").asString()).isEqualTo("SKU-000001");
        assertThat(first.body().has("cost_price")).isFalse();
        // A retry after a lost response must not create a second product or double the stock.
        Reply retry = operator.post("/api/v1/products", body);
        assertThat(retry.status()).isEqualTo(200);
        assertThat(retry.body().get("id").asString()).isEqualTo(id);
        assertThat(retry.body().get("stock_qty").asInt()).isEqualTo(6);

        // No photograph yet, so it cannot be submitted.
        assertThat(operator.post("/api/v1/workflow", workflow("SUBMIT", id, "")).body().get("failed").get(0)
                .get("problem").asString()).contains("photograph");
        byte[] photo = jpeg(800, 600);
        String imageId = operator.upload("/api/v1/products/" + id + "/images", photo).body().get("id").asString();
        assertThat(operator.upload("/api/v1/products/" + id + "/images", photo).body().get("id").asString()).isEqualTo(imageId);
        assertThat(operator.post("/api/v1/workflow", workflow("SUBMIT", id, "")).body().get("done").size()).isEqualTo(1);

        // Separation of duties.
        assertThat(operator.post("/api/v1/workflow", workflow("APPROVE", id, "")).status()).isEqualTo(403);
        assertThat(owner.post("/api/v1/workflow", workflow("APPROVE", id, "")).body().get("failed").get(0)
                .get("problem").asString()).contains("title");
        JsonNode current = owner.get("/api/v1/products/" + id).body();
        assertThat(owner.put("/api/v1/products/" + id, """
                {"version":%d,"barcode":"4006381333931","title":"Ganesha statue","description":"8 inch",
                 "sellingPrice":450,"mrp":500,"costPrice":210}""".formatted(current.get("version").asInt())).status())
                .isEqualTo(200);

        String slug = owner.get("/api/v1/auth/me").body().get("business").get("slug").asString();
        Client shopper = new Client();
        assertThat(shopper.get("/api/public/catalogue/" + slug).status()).isEqualTo(404);
        assertThat(owner.put("/api/v1/business",
                "{\"name\":\"Flow Store\",\"currency\":\"INR\",\"timeZone\":\"Asia/Kolkata\",\"catalogueOn\":true}").status())
                .isEqualTo(204);
        assertThat(owner.post("/api/v1/workflow", workflow("APPROVE", id, "")).body().get("done").size()).isEqualTo(1);
        assertThat(shopper.get("/api/public/catalogue/" + slug).body().get("total").asInt()).isZero();
        assertThat(shopper.get("/api/public/catalogue/" + slug + "/images/" + imageId + "/thumb").status()).isEqualTo(404);

        assertThat(owner.post("/api/v1/workflow", workflow("PUBLISH", id, "")).body().get("done").size()).isEqualTo(1);
        Reply published = shopper.get("/api/public/catalogue/" + slug);
        assertThat(published.body().get("items").get(0).get("title").asString()).isEqualTo("Ganesha statue");
        assertThat(published.text()).doesNotContain("cost_price").doesNotContain("stock_qty");
        assertThat(shopper.get("/api/public/catalogue/" + slug + "/images/" + imageId + "/thumb").status()).isEqualTo(200);
        assertThat(shopper.get("/api/public/catalogue/" + slug + "/images/" + imageId + "/original").status()).isEqualTo(404);
        // Publishing never changes stock.
        assertThat(owner.get("/api/v1/products/" + id).body().get("stock_qty").asInt()).isEqualTo(6);
        assertThat(owner.get("/api/v1/export/products.csv").text()).contains("Ganesha statue");
        assertThat(owner.get("/api/v1/dashboard").body().get("totals").get("published").asInt()).isEqualTo(1);
    }

    @Test
    void oneTenantCannotSeeOrTouchAnother() throws IOException {
        Client a = owner("Tenant A");
        Client b = owner("Tenant B");
        String id = a.post("/api/v1/products", capture(UUID.randomUUID(), "A-1", ",\"quantity\":1")).body().get("id").asString();
        String imageId = a.upload("/api/v1/products/" + id + "/images", jpeg(50, 50)).body().get("id").asString();

        assertThat(b.get("/api/v1/products").body().get("total").asInt()).isZero();
        assertThat(b.get("/api/v1/products/" + id).status()).isEqualTo(404);
        assertThat(b.get("/api/v1/images/" + imageId + "/thumb").status()).isEqualTo(404);
        assertThat(b.get("/api/v1/barcodes?code=A-1").body().get("product").isNull()).isTrue();
        assertThat(b.upload("/api/v1/products/" + id + "/images", jpeg(60, 60)).status()).isEqualTo(404);
        assertThat(b.post("/api/v1/products/" + id + "/count",
                "{\"requestId\":\"" + UUID.randomUUID() + "\",\"quantity\":99}").status()).isEqualTo(404);
        assertThat(b.post("/api/v1/workflow", workflow("ARCHIVE", id, "")).body().get("done").size()).isZero();
        assertThat(b.get("/api/v1/export/products.csv").text()).doesNotContain("A-1");
        // The same barcode in another business is a different product.
        assertThat(b.post("/api/v1/products", capture(UUID.randomUUID(), "A-1", "")).status()).isEqualTo(201);

        // The database itself hides tenant rows from a query that forgets to bind a tenant.
        assertThat(db.sql("select count(*) from product").query(Long.class).single()).isZero();
        assertThatThrownBy(() -> db.sql("delete from stock_movement").update()).rootCause().hasMessageContaining("permission denied");
    }

    @Test
    void concurrentStockMovementsNeverGoNegative() throws Exception {
        Client owner = owner("Stock Store");
        String id = owner.post("/api/v1/products", capture(UUID.randomUUID(), "", ",\"quantity\":5")).body().get("id").asString();
        try (var pool = Executors.newFixedThreadPool(8)) {
            List<java.util.concurrent.Future<Integer>> results = pool.invokeAll(java.util.stream.IntStream.range(0, 8)
                    .<java.util.concurrent.Callable<Integer>>mapToObj(i -> () -> owner.post("/api/v1/products/" + id + "/movements",
                            "{\"requestId\":\"%s\",\"delta\":-1,\"kind\":\"DAMAGE\"}".formatted(UUID.randomUUID())).status())
                    .toList());
            long accepted = 0;
            for (var f : results) {
                accepted += f.get() == 200 ? 1 : 0;
            }
            assertThat(accepted).isEqualTo(5);
        }
        assertThat(owner.get("/api/v1/products/" + id).body().get("stock_qty").asInt()).isZero();
    }

    @Test
    void rejectsUnsafeInput() {
        Client owner = owner("Guard Store");
        assertThat(owner.send("POST", "/api/v1/products", "{}", "application/json", false, null).status()).isEqualTo(403);
        assertThat(new Client().get("/api/v1/products").status()).isEqualTo(401);
        assertThat(owner.post("/api/v1/products", capture(UUID.randomUUID(), "4006381333932", "")).status()).isEqualTo(400);
        assertThat(owner.post("/api/v1/products",
                capture(UUID.randomUUID(), "", ",\"sellingPrice\":600,\"mrp\":500")).status()).isEqualTo(400);
        assertThat(owner.post("/api/v1/products", capture(UUID.randomUUID(), "DUP", "")).status()).isEqualTo(201);
        assertThat(owner.post("/api/v1/products", capture(UUID.randomUUID(), "DUP", "")).status()).isEqualTo(409);
        String id = owner.get("/api/v1/products?q=DUP").body().get("items").get(0).get("id").asString();
        assertThat(owner.upload("/api/v1/products/" + id + "/images", "<script>".getBytes()).status()).isEqualTo(400);
    }

    @Test
    void locksAccountAfterRepeatedWrongPasswordsAndEndsSessionsOnDeactivation() {
        Client owner = owner("Lock Store");
        Client operator = member(owner, "OPERATOR");
        String email = operator.get("/api/v1/auth/me").body().get("email").asString();
        String userId = operator.get("/api/v1/auth/me").body().get("id").asString();
        assertThat(owner.send("PATCH", "/api/v1/users/" + userId, "{\"active\":false}", "application/json", true, null)
                .status()).isEqualTo(204);
        assertThat(operator.get("/api/v1/auth/me").status()).isEqualTo(401);
        for (int i = 0; i < 5; i++) {
            new Client().post("/api/v1/auth/login", "{\"email\":\"%s\",\"password\":\"wrong-password\"}".formatted(email));
        }
        assertThat(new Client().post("/api/v1/auth/login",
                "{\"email\":\"%s\",\"password\":\"long-test-password\"}".formatted(email)).status()).isEqualTo(429);
    }

    private static byte[] png(int w, int h) throws IOException {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB), "png", out);
        return out.toByteArray();
    }

    private Reply result(Client c, String jobId, String json, byte[] cutout) {
        var out = new ByteArrayOutputStream();
        out.writeBytes(("--b\r\nContent-Disposition: form-data; name=\"result\"\r\nContent-Type: application/json\r\n\r\n"
                + json + "\r\n").getBytes(StandardCharsets.UTF_8));
        if (cutout != null) {
            out.writeBytes(("--b\r\nContent-Disposition: form-data; name=\"cutout\"; filename=\"c.png\"\r\n"
                    + "Content-Type: image/png\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            out.writeBytes(cutout);
            out.writeBytes("\r\n".getBytes(StandardCharsets.UTF_8));
        }
        out.writeBytes("--b--\r\n".getBytes(StandardCharsets.UTF_8));
        return c.send("POST", "/api/worker/v1/jobs/" + jobId + "/result", null, "multipart/form-data; boundary=b", true,
                out.toByteArray());
    }

    @Test
    void aiOutputIsOnlyAProposalUntilAPersonAcceptsIt() throws IOException {
        Client owner = owner("AI Store");
        Client operator = member(owner, "OPERATOR");
        String id = operator.post("/api/v1/products", capture(UUID.randomUUID(), "", ",\"sellingPrice\":400,\"quantity\":1"))
                .body().get("id").asString();
        String imageId = operator.upload("/api/v1/products/" + id + "/images", jpeg(300, 300)).body().get("id").asString();
        owner.post("/api/v1/categories", "{\"name\":\"Idols\"}");

        // Pairing queues the photograph that was taken before there was a worker.
        assertThat(operator.post("/api/v1/ai/workers", "{\"name\":\"x\"}").status()).isEqualTo(403);
        Reply paired = owner.post("/api/v1/ai/workers", "{\"name\":\"Shop PC\"}");
        assertThat(paired.body().get("queued").asInt()).isEqualTo(1);
        String token = paired.body().get("token").asString();
        operator.post("/api/v1/workflow", workflow("SUBMIT", id, ""));

        Client w = new Client().bearer(token);
        String claim = "{\"kinds\":[\"PHOTO\",\"DESCRIBE\"]}";
        assertThat(new Client().bearer("wrong").post("/api/worker/v1/claim", claim).status()).isEqualTo(401);
        JsonNode photo = w.post("/api/worker/v1/claim", claim).body();
        assertThat(photo.get("kind").asString()).isEqualTo("PHOTO");
        String photoJob = photo.get("id").asString();
        assertThat(w.get("/api/worker/v1/jobs/" + photoJob + "/images/" + imageId).status()).isEqualTo(200);

        // Another business's worker can neither see the job nor the photograph.
        Client other = owner("Other AI Store");
        Client intruder = new Client().bearer(
                other.post("/api/v1/ai/workers", "{\"name\":\"y\"}").body().get("token").asString());
        assertThat(intruder.post("/api/worker/v1/claim", claim).status()).isEqualTo(204);
        assertThat(intruder.get("/api/worker/v1/jobs/" + photoJob + "/images/" + imageId).status()).isEqualTo(409);

        assertThat(result(w, photoJob, """
                {"photo":{"sharpness":12.5,"brightness":90,"issues":["Blurred"],"ocrText":"MRP 499","mrp":499},"durationMs":10}
                """, png(300, 300)).status()).isEqualTo(204);
        JsonNode describe = w.post("/api/worker/v1/claim", claim).body();
        assertThat(describe.get("categories").get(0).asString()).isEqualTo("Idols");
        assertThat(result(w, describe.get("id").asString(), """
                {"description":{"title":"Golden idol","description":"A golden coloured idol.","category":"Invented"},
                 "model":"test-model","durationMs":10}""", null).status()).isEqualTo(204);

        // Nothing has changed on the product yet, and an invented category is dropped.
        assertThat(owner.get("/api/v1/products/" + id).body().get("title").asString()).isEmpty();
        JsonNode ai = owner.get("/api/v1/products/" + id + "/ai").body();
        assertThat(ai.get("suggestions").size()).isEqualTo(3);
        assertThat(ai.get("images").get(0).get("has_cutout").asBoolean()).isTrue();
        assertThat(other.get("/api/v1/products/" + id + "/ai").body().get("suggestions").size()).isZero();
        for (JsonNode s : ai.get("suggestions")) {
            String path = "/api/v1/products/" + id + "/suggestions/" + s.get("id").asString();
            assertThat(operator.post(path, "{\"accept\":true}").status()).isEqualTo(403);
            assertThat(owner.post(path, "{\"accept\":true}").status()).isEqualTo(204);
        }
        JsonNode product = owner.get("/api/v1/products/" + id).body();
        assertThat(product.get("title").asString()).isEqualTo("Golden idol");
        assertThat(product.get("mrp").asInt()).isEqualTo(499);
        assertThat(owner.post("/api/v1/products/" + id + "/images/" + imageId + "/cutout", "{\"use\":true}").status())
                .isEqualTo(204);
        assertThat(owner.get("/api/v1/images/" + imageId + "/cutout").status()).isEqualTo(200);

        // The public sees the chosen copy, never the cut-out file names or the original.
        owner.post("/api/v1/workflow", workflow("APPROVE", id, ""));
        owner.post("/api/v1/workflow", workflow("PUBLISH", id, ""));
        String slug = owner.get("/api/v1/auth/me").body().get("business").get("slug").asString();
        owner.send("PUT", "/api/v1/business", "{\"name\":\"AI Store\",\"currency\":\"INR\",\"timeZone\":\"Asia/Kolkata\",\"catalogueOn\":true}",
                "application/json", true, null);
        String pub = "/api/public/catalogue/" + slug + "/images/" + imageId + "/";
        assertThat(new Client().get(pub + "display").status()).isEqualTo(200);
        assertThat(new Client().get(pub + "transparent").status()).isEqualTo(404);
    }

    @Test
    void failedJobsBackOffThenStopAndRevokedWorkersAreShutOut() throws IOException {
        Client owner = owner("Retry Store");
        Reply paired = owner.post("/api/v1/ai/workers", "{\"name\":\"PC\"}");
        Client w = new Client().bearer(paired.body().get("token").asString());
        String id = owner.post("/api/v1/products", capture(UUID.randomUUID(), "", "")).body().get("id").asString();
        owner.upload("/api/v1/products/" + id + "/images", jpeg(40, 40));
        String claim = "{\"kinds\":[\"PHOTO\"]}";
        String job = w.post("/api/worker/v1/claim", claim).body().get("id").asString();
        assertThat(w.post("/api/worker/v1/jobs/" + job + "/fail", "{\"error\":\"out of memory\"}").status()).isEqualTo(204);
        // Waiting for its backoff, so not offered again yet, and the old lease is gone.
        assertThat(w.post("/api/worker/v1/claim", claim).status()).isEqualTo(204);
        assertThat(w.post("/api/worker/v1/jobs/" + job + "/heartbeat", "{}").status()).isEqualTo(409);
        assertThat(owner.post("/api/v1/ai/jobs/" + job, "{\"action\":\"CANCEL\"}").status()).isEqualTo(204);
        assertThat(owner.post("/api/v1/ai/jobs/" + job, "{\"action\":\"RETRY\"}").status()).isEqualTo(204);
        assertThat(w.post("/api/worker/v1/claim", claim).status()).isEqualTo(200);
        assertThat(owner.send("DELETE", "/api/v1/ai/workers/" + paired.body().get("id").asString(), null, null, true, null)
                .status()).isEqualTo(204);
        assertThat(w.post("/api/worker/v1/claim", claim).status()).isEqualTo(401);
    }

    private Reply file(Client c, String path, String name, byte[] bytes) {
        var out = new ByteArrayOutputStream();
        out.writeBytes(("--b\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" + name + "\"\r\n"
                + "Content-Type: application/octet-stream\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.writeBytes(bytes);
        out.writeBytes("\r\n--b--\r\n".getBytes(StandardCharsets.UTF_8));
        return c.send("POST", path, null, "multipart/form-data; boundary=b", true, out.toByteArray());
    }

    @Test
    void supplierImportCreatesDraftsOnlyAndNeedsPermissionForSupplierPhotos() throws IOException {
        Client owner = owner("Import Store");
        Client operator = member(owner, "OPERATOR");
        Reply preview = file(owner, "/api/v1/imports/preview", "a.csv",
                "Name,Price,Code\n\"Lamp, brass\",\"1,200\",L1\nLamp two,abc,L2\n".getBytes(StandardCharsets.UTF_8));
        assertThat(preview.body().get("rows").get(0).get(0).asString()).isEqualTo("Lamp, brass");

        var book = new org.apache.poi.xssf.usermodel.XSSFWorkbook();
        var sheet = book.createSheet();
        sheet.createRow(0).createCell(0).setCellValue("Name");
        sheet.createRow(1).createCell(0).setCellValue("From Excel");
        var xlsx = new ByteArrayOutputStream();
        book.write(xlsx);
        book.close();
        assertThat(file(owner, "/api/v1/imports/preview", "a.xlsx", xlsx.toByteArray()).body().get("rows").get(0).get(0)
                .asString()).isEqualTo("From Excel");
        assertThat(file(owner, "/api/v1/imports/preview", "a.pdf", new byte[]{1, 2}).status()).isEqualTo(400);

        var pdf = new org.apache.pdfbox.pdmodel.PDDocument();
        var page = new org.apache.pdfbox.pdmodel.PDPage();
        pdf.addPage(page);
        try (var text = new org.apache.pdfbox.pdmodel.PDPageContentStream(pdf, page)) {
            var font = new org.apache.pdfbox.pdmodel.font.PDType1Font(org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName.HELVETICA);
            String[][] table = {{"Name", "Price"}, {"Brass lamp", "450"}};
            for (int row = 0; row < table.length; row++) {
                for (int col = 0; col < 2; col++) {
                    text.beginText();
                    text.setFont(font, 12);
                    text.newLineAtOffset(72 + col * 220, 700 - row * 20);
                    text.showText(table[row][col]);
                    text.endText();
                }
            }
        }
        var pdfBytes = new ByteArrayOutputStream();
        pdf.save(pdfBytes);
        pdf.close();
        Reply fromPdf = file(owner, "/api/v1/imports/preview", "a.pdf", pdfBytes.toByteArray());
        assertThat(fromPdf.status()).isEqualTo(200);
        assertThat(fromPdf.body().get("rows").get(0).get(0).asString()).isEqualTo("Brass lamp");

        String supplier = owner.post("/api/v1/suppliers", "{\"name\":\"Acme\"}").body().get("id").asString();
        String rows = "[{\"title\":\"Lamp\",\"sellingPrice\":\"Rs. 1,200\",\"supplierRef\":\"L1\"},"
                + "{\"title\":\"Lamp two\",\"sellingPrice\":\"abc\"},{\"title\":\"Lamp\"}]";
        String request = "{\"supplierId\":\"%s\",\"fileName\":\"a.csv\",\"dryRun\":%s,\"rows\":%s}";
        assertThat(operator.post("/api/v1/imports", request.formatted(supplier, false, rows)).status()).isEqualTo(403);
        assertThat(owner.post("/api/v1/imports", request.formatted(supplier, true, rows)).body().get("created").asInt()).isEqualTo(1);
        assertThat(owner.get("/api/v1/products").body().get("total").asInt()).isZero();
        assertThat(owner.post("/api/v1/imports", request.formatted(supplier, false, rows)).body().get("problems").size()).isEqualTo(2);
        assertThat(owner.post("/api/v1/imports", request.formatted(supplier, false, rows)).body().get("created").asInt()).isZero();
        JsonNode p = owner.get("/api/v1/products").body().get("items").get(0);
        String id = p.get("id").asString();
        assertThat(p.get("status").asString()).isEqualTo("DRAFT");
        assertThat(p.get("stock_verified").asBoolean()).isFalse();

        var zipped = new ByteArrayOutputStream();
        try (var zip = new java.util.zip.ZipOutputStream(zipped)) {
            zip.putNextEntry(new java.util.zip.ZipEntry("../../L1.jpg"));
            zip.write(jpeg(50, 50));
            zip.putNextEntry(new java.util.zip.ZipEntry("nobody.jpg"));
            zip.write(jpeg(51, 51));
        }
        Reply pictures = file(owner, "/api/v1/imports/images?supplierId=" + supplier, "p.zip", zipped.toByteArray());
        assertThat(pictures.body().get("results").get(0).get("result").asString()).isEqualTo("Added");
        assertThat(pictures.body().get("results").get(1).get("result").asString()).isEqualTo("No product matches.");

        assertThat(owner.post("/api/v1/inventory/reconcile", "{\"requestId\":\"%s\",\"apply\":true,\"lines\":[{\"sku\":\"SKU-000001\",\"quantity\":4}]}"
                .formatted(UUID.randomUUID())).status()).isEqualTo(200);
        assertThat(owner.get("/api/v1/products/" + id).body().get("stock_qty").asInt()).isEqualTo(4);
        owner.post("/api/v1/workflow", workflow("SUBMIT", id, ""));
        owner.post("/api/v1/workflow", workflow("APPROVE", id, ""));
        assertThat(owner.post("/api/v1/workflow", workflow("PUBLISH", id, "")).body().get("failed").get(0).get("problem")
                .asString()).contains("permission");
        assertThat(owner.get("/api/v1/products/" + id).body().get("marketing_image_id").isNull()).isTrue();
        assertThat(owner.put("/api/v1/suppliers/" + supplier, "{\"imagePermission\":true,\"permissionNote\":\"Email 1 Dec\"}")
                .status()).isEqualTo(200);
        assertThat(owner.post("/api/v1/workflow", workflow("PUBLISH", id, "")).body().get("done").size()).isEqualTo(1);

        // Another business sees none of it and cannot attach to it.
        Client other = owner("Other Import Store");
        assertThat(other.get("/api/v1/suppliers").body().size()).isZero();
        assertThat(other.post("/api/v1/imports", request.formatted(supplier, false, rows)).status()).isEqualTo(400);
        String store = other.post("/api/v1/stores", "{\"name\":\"Theirs\"}").body().get("id").asString();
        assertThat(owner.put("/api/v1/products/" + id + "/placement", "{\"storeId\":\"" + store + "\"}").status()).isEqualTo(400);
    }

    private String published(Client owner, String title, int price, int quantity) throws IOException {
        String id = owner.post("/api/v1/products", capture(UUID.randomUUID(), "",
                ",\"title\":\"%s\",\"sellingPrice\":%d,\"quantity\":%d".formatted(title, price, quantity)))
                .body().get("id").asString();
        owner.upload("/api/v1/products/" + id + "/images", jpeg(60, 60));
        for (String action : new String[]{"SUBMIT", "APPROVE", "PUBLISH"}) {
            owner.post("/api/v1/workflow", workflow(action, id, ""));
        }
        return id;
    }

    private String openShop(Client owner, String name, String extra) {
        owner.put("/api/v1/business", "{\"name\":\"%s\",\"currency\":\"INR\",\"timeZone\":\"Asia/Kolkata\",\"catalogueOn\":true%s}"
                .formatted(name, extra));
        return owner.get("/api/v1/auth/me").body().get("business").get("slug").asString();
    }

    @Test
    void cataloguesShowOnlyChosenPublishedProductsAndConsentIsRecorded() throws IOException {
        Client owner = owner("Share Store");
        String one = published(owner, "One", 10, 1);
        published(owner, "Two", 20, 1);
        String slug = openShop(owner, "Share Store", "");
        String body = "{\"name\":\"Picks\",\"template\":\"GRID\",\"productIds\":[\"" + one + "\"]}";
        String collection = owner.post("/api/v1/collections", body).body().get("id").asString();
        JsonNode shown = new Client().get("/api/public/catalogue/" + slug + "?collection=" + collection).body();
        assertThat(shown.get("total").asInt()).isEqualTo(1);
        assertThat(new Client().get("/api/public/catalogue/" + slug + "?sku=SKU-000002").body().get("items").get(0).get("title")
                .asString()).isEqualTo("Two");

        String customer = owner.post("/api/v1/customers", "{\"name\":\"Asha\",\"phone\":\"98000 00000\"}").body().get("id").asString();
        assertThat(owner.get("/api/v1/customers").body().get(0).get("marketing_consent").asBoolean()).isFalse();
        assertThat(owner.post("/api/v1/customers/" + customer + "/consent", "{\"granted\":true,\"source\":\"In shop\"}").status())
                .isEqualTo(204);
        assertThat(member(owner, "OPERATOR").get("/api/v1/customers").status()).isEqualTo(403);

        Client other = owner("Other Share Store");
        assertThat(other.post("/api/v1/collections", body).status()).isEqualTo(400);
        assertThat(other.get("/api/v1/customers").body().size()).isZero();
        assertThat(other.post("/api/v1/customers/" + customer + "/consent", "{\"granted\":false,\"source\":\"x\"}").status())
                .isEqualTo(404);
    }

    @Test
    void brandDesignsAndCalendarStayInsideTheBusiness() {
        Client owner = owner("Design Store");
        assertThat(owner.put("/api/v1/brand", "{\"primaryColor\":\"red\",\"accentColor\":\"#000000\",\"tagline\":\"\"}").status())
                .isEqualTo(400);
        assertThat(owner.put("/api/v1/brand", "{\"primaryColor\":\"#112233\",\"accentColor\":\"#000000\",\"tagline\":\"Hi\",\"logo\":\"javascript:x\"}")
                .status()).isEqualTo(400);
        assertThat(owner.put("/api/v1/brand", "{\"primaryColor\":\"#112233\",\"accentColor\":\"#000000\",\"tagline\":\"Hi\"}")
                .status()).isEqualTo(200);
        String design = owner.post("/api/v1/designs", "{\"kind\":\"POSTER\",\"name\":\"A\",\"data\":\"{}\"}").body().get("id").asString();
        String entry = owner.post("/api/v1/calendar", "{\"onDate\":\"2027-01-05\",\"channel\":\"Instagram\",\"caption\":\"Sale\"}")
                .body().get("id").asString();
        assertThat(owner.get("/api/v1/calendar").body().get(0).get("on_date").asString()).isEqualTo("2027-01-05");

        Client other = owner("Other Design Store");
        assertThat(other.get("/api/v1/brand").body().get("tagline").asString()).isEmpty();
        assertThat(other.get("/api/v1/designs?kind=POSTER").body().size()).isZero();
        assertThat(other.send("DELETE", "/api/v1/designs/" + design, null, null, true, null).status()).isEqualTo(404);
        assertThat(other.put("/api/v1/calendar/" + entry, "{\"done\":true}").status()).isEqualTo(404);
    }

    @Test
    void ordersTakeNoMoneyDeductStockOnConfirmationAndStayInTheirBusiness() throws IOException {
        Client owner = owner("Order Store");
        String id = published(owner, "Lamp", 500, 3);
        String slug = openShop(owner, "Order Store", "");
        String order = "{\"requestId\":\"%s\",\"name\":\"Ravi\",\"phone\":\"9800000001\",\"fulfilment\":\"PICKUP\","
                + "\"marketingConsent\":true,\"lines\":[{\"productId\":\"" + id + "\",\"quantity\":%d}]}";
        String path = "/api/public/catalogue/" + slug + "/orders";
        assertThat(new Client().post(path, order.formatted(UUID.randomUUID(), 1)).status()).isEqualTo(404);
        assertThat(owner.put("/api/v1/storefront", "{\"storeOn\":true,\"deliveryOn\":false,\"deliveryFee\":0,\"loyaltyRate\":10}")
                .status()).isEqualTo(200);
        assertThat(new Client().post(path, order.formatted(UUID.randomUUID(), 4)).status()).isEqualTo(409);
        UUID request = UUID.randomUUID();
        assertThat(new Client().post(path, order.formatted(request, 2)).body().get("total").asInt()).isEqualTo(1000);
        assertThat(new Client().post(path, order.formatted(request, 2)).body().get("number").asInt()).isEqualTo(1);
        assertThat(owner.get("/api/v1/products/" + id).body().get("stock_qty").asInt()).isEqualTo(3);

        Client other = owner("Other Order Store");
        JsonNode placed = owner.get("/api/v1/orders").body().get("orders");
        assertThat(placed.size()).isEqualTo(1);
        String orderId = placed.get(0).get("id").asString();
        assertThat(other.get("/api/v1/orders").body().get("orders").size()).isZero();
        assertThat(other.post("/api/v1/orders/" + orderId, "{\"action\":\"CONFIRM\"}").status()).isEqualTo(404);
        assertThat(member(owner, "OPERATOR").get("/api/v1/orders").status()).isEqualTo(403);

        String act = "/api/v1/orders/" + orderId;
        assertThat(owner.post(act, "{\"action\":\"CONFIRM\"}").status()).isEqualTo(204);
        assertThat(owner.get("/api/v1/products/" + id).body().get("stock_qty").asInt()).isEqualTo(1);
        assertThat(owner.post(act, "{\"action\":\"CONFIRM\"}").status()).isEqualTo(409);
        assertThat(owner.post(act, "{\"action\":\"FULFIL\"}").status()).isEqualTo(204);
        assertThat(owner.post(act, "{\"action\":\"CANCEL\"}").status()).isEqualTo(409);
        JsonNode customer = owner.get("/api/v1/customers").body().get(0);
        assertThat(customer.get("points").asInt()).isEqualTo(100);
        String points = "/api/v1/customers/" + customer.get("id").asString() + "/points";
        assertThat(owner.post(points, "{\"points\":-101,\"reason\":\"x\"}").status()).isEqualTo(409);
        assertThat(owner.post(points, "{\"points\":-100,\"reason\":\"Redeemed\"}").status()).isEqualTo(204);
        assertThat(new Client().post("/api/public/catalogue/" + slug + "/enquiries",
                "{\"name\":\"Ravi\",\"phone\":\"9800000001\",\"message\":\"Bigger size?\"}").status()).isEqualTo(201);
        assertThat(owner.get("/api/v1/orders").body().get("enquiries").size()).isEqualTo(1);
    }

    @Test
    void channelFeedListsOnlyCompleteProductsAndMarketplaceOrdersImportOnce() throws IOException {
        Client owner = owner("Feed Store");
        String id = published(owner, "=Lamp", 100, 5);
        openShop(owner, "Feed Store", "");
        JsonNode google = owner.get("/api/v1/channels").body().get("feeds").get(0);
        assertThat(google.get("ready").asInt()).isZero();
        assertThat(google.get("problems").get(0).get("problem").asString()).isEqualTo("No description");
        int version = owner.get("/api/v1/products/" + id).body().get("version").asInt();
        owner.put("/api/v1/products/" + id, "{\"version\":" + version + ",\"title\":\"=Lamp\",\"description\":\"A lamp\",\"sellingPrice\":100}");
        Reply feed = owner.get("/api/v1/channels/GOOGLE/feed.csv");
        assertThat(feed.status()).isEqualTo(200);
        assertThat(feed.text()).contains("\"'=Lamp\"", "\"100.00 INR\"", "\"in_stock\"", "/p/SKU-000001");
        assertThat(owner.get("/api/v1/channels").body().get("feeds").get(1).get("ready").asInt()).isZero();

        String body = "{\"channel\":\"Amazon\",\"lines\":[{\"orderRef\":\"A-1\",\"sku\":\"SKU-000001\",\"quantity\":2,\"price\":110}]}";
        assertThat(owner.post("/api/v1/channels/orders", body).body().get("imported").asInt()).isEqualTo(1);
        assertThat(owner.post("/api/v1/channels/orders", body).body().get("imported").asInt()).isZero();
        String order = owner.get("/api/v1/orders").body().get("orders").get(0).get("id").asString();
        assertThat(owner.post("/api/v1/orders/" + order, "{\"action\":\"CONFIRM\"}").status()).isEqualTo(204);
        assertThat(owner.get("/api/v1/products/" + id).body().get("stock_qty").asInt()).isEqualTo(3);
        Client other = owner("Other Feed Store");
        assertThat(other.post("/api/v1/channels/orders", body).body().get("imported").asInt()).isZero();
        assertThat(member(owner, "OPERATOR").get("/api/v1/channels").status()).isEqualTo(403);
    }

    @Test
    void insightsCountConfirmedOrdersAndOnlyTheOwnerApprovesAdSpend() throws IOException {
        Client owner = owner("Insight Store");
        published(owner, "Bowl", 50, 4);
        openShop(owner, "Insight Store", "");
        owner.post("/api/v1/channels/orders",
                "{\"channel\":\"Amazon\",\"lines\":[{\"orderRef\":\"I-1\",\"sku\":\"SKU-000001\",\"quantity\":4,\"price\":50}]}");
        assertThat(owner.get("/api/v1/insights").body().get("totals").get("orders").asInt()).isZero();
        String order = owner.get("/api/v1/orders").body().get("orders").get(0).get("id").asString();
        owner.post("/api/v1/orders/" + order, "{\"action\":\"CONFIRM\"}");
        JsonNode insights = owner.get("/api/v1/insights").body();
        assertThat(insights.get("totals").get("revenue").asInt()).isEqualTo(200);
        assertThat(insights.get("stock").get("out").size()).isEqualTo(1);
        assertThat(insights.get("stock").get("runningOut").size()).isZero();

        Client manager = member(owner, "MANAGER");
        Reply plan = manager.post("/api/v1/ads", "{\"name\":\"Diwali\",\"platform\":\"Instagram\",\"copy\":\"Bowls\","
                + "\"budget\":500,\"startsOn\":\"2027-01-01\",\"endsOn\":\"2027-01-07\"}");
        assertThat(plan.status()).isEqualTo(201);
        String id = plan.body().get("id").asString();
        assertThat(manager.post("/api/v1/ads/" + id, "{\"action\":\"APPROVE\"}").status()).isEqualTo(403);
        assertThat(manager.post("/api/v1/ads/" + id, "{\"action\":\"FINISH\",\"spent\":1}").status()).isEqualTo(409);
        assertThat(owner.post("/api/v1/ads/" + id, "{\"action\":\"APPROVE\"}").status()).isEqualTo(204);
        Client other = owner("Nosy Store");
        assertThat(other.get("/api/v1/ads").body().size()).isZero();
        assertThat(other.post("/api/v1/ads/" + id, "{\"action\":\"CANCEL\"}").status()).isEqualTo(409);
        assertThat(other.get("/api/v1/insights").body().get("totals").get("orders").asInt()).isZero();
    }

    @Test
    void automationMakesOneTaskAndPlanLimitsHold() throws IOException {
        Client owner = owner("Limit Store");
        published(owner, "Cup", 20, 1);
        assertThat(owner.put("/api/v1/automations/LOW_STOCK", "{\"enabled\":true}").status()).isEqualTo(204);
        assertThat(owner.post("/api/v1/automations/run", "{}").body().get("created").asInt()).isEqualTo(1);
        assertThat(owner.post("/api/v1/automations/run", "{}").body().get("created").asInt()).isZero();
        Client other = owner("Unlimited Store");
        assertThat(other.post("/api/v1/automations/run", "{}").body().get("created").asInt()).isZero();

        String slug = owner.get("/api/v1/auth/me").body().get("business").get("slug").asString();
        asAdmin("update tenant set max_users = 1, max_products = 1, suspended = false where slug = '" + slug + "'");
        Reply second = owner.post("/api/v1/users",
                "{\"fullName\":\"B\",\"email\":\"limit-b@example.test\",\"password\":\"long-password-1\",\"role\":\"OPERATOR\"}");
        assertThat(second.status()).isEqualTo(409);
        assertThat(second.body().get("detail").asString()).contains("1 active team members");
        assertThat(owner.post("/api/v1/products", capture(UUID.randomUUID(), "", "")).status()).isEqualTo(409);
        assertThat(owner.get("/api/v1/plan").body().get("products").asInt()).isEqualTo(1);
        asAdmin("update tenant set suspended = true where slug = '" + slug + "'");
        assertThat(owner.get("/api/v1/plan").status()).isEqualTo(401);
    }

    /** Stands in for scripts/tenant.sh. */
    private void asAdmin(String sql) {
        db.sql(sql).update();
    }

    @Test
    void supplierLinkTakesFilesForOneBusinessAndPhotosCanBeSearched() throws IOException {
        Client owner = owner("Portal Store");
        String product = published(owner, "Mug", 10, 1);
        owner.upload("/api/v1/products/" + product + "/images", jpeg(90, 90));
        Reply found = file(owner, "/api/v1/images/search", "q.jpg", jpeg(90, 90));
        assertThat(found.body().get(0).get("sku").asString()).isEqualTo("SKU-000001");

        String supplier = owner.post("/api/v1/suppliers", "{\"name\":\"Maker\"}").body().get("id").asString();
        String path = owner.post("/api/v1/suppliers/" + supplier + "/link", "{}").body().get("path").asString();
        Client visitor = new Client();
        String api = "/api/public" + path.replace("/supply/", "/supplier/");
        assertThat(visitor.get(api).body().get("business").asString()).isEqualTo("Portal Store");
        assertThat(file(visitor, api, "list.exe", new byte[]{1}).status()).isEqualTo(400);
        assertThat(file(visitor, api, "list.csv", "name,price\nMug,10".getBytes()).status()).isEqualTo(201);
        assertThat(owner.get("/api/v1/supplier-uploads").body().size()).isEqualTo(1);
        Client other = owner("Other Portal Store");
        assertThat(other.get("/api/v1/supplier-uploads").body().size()).isZero();
        assertThat(other.post("/api/v1/suppliers/" + supplier + "/link", "{}").status()).isEqualTo(400);
        assertThat(file(other, "/api/v1/images/search", "q.jpg", jpeg(90, 90)).body().size()).isZero();
        owner.send("DELETE", "/api/v1/suppliers/" + supplier + "/link", null, null, true, null);
        assertThat(visitor.get(api).status()).isEqualTo(404);
    }

    /** A new table that carries a tenant must be protected, or be listed here with its reason. */
    @Test
    void everyTenantTableHasForcedRowSecurity() {
        var unprotected = db.sql("""
                select c.relname from pg_class c join pg_attribute a on a.attrelid = c.oid and a.attname = 'tenant_id'
                join pg_namespace n on n.oid = c.relnamespace
                where c.relkind = 'r' and n.nspname = 'public'
                  and not (c.relrowsecurity and c.relforcerowsecurity
                           and exists (select 1 from pg_policy p where p.polrelid = c.oid))""").query(String.class).set();
        // app_user: signing in needs the row before the business is known. ai_worker: a worker's token names it likewise.
        assertThat(unprotected).containsExactlyInAnyOrder("app_user", "ai_worker");
    }

    @Test
    void onlyTheOwnerExportsOrErasesACustomer() throws IOException {
        Client owner = owner("Privacy Store");
        String id = owner.post("/api/v1/customers", "{\"name\":\"Asha\",\"phone\":\"9876543210\"}").body().get("id").asString();
        assertThat(member(owner, "MANAGER").get("/api/v1/customers/" + id + "/export").status()).isEqualTo(403);
        assertThat(owner("Prying Store").get("/api/v1/customers/" + id + "/export").status()).isEqualTo(404);
        assertThat(owner.get("/api/v1/customers/" + id + "/export").body().get("customer").get("name").asString()).isEqualTo("Asha");
        assertThat(owner.post("/api/v1/customers/" + id + "/erase", "{}").status()).isEqualTo(204);
        assertThat(owner.get("/api/v1/customers/" + id + "/export").body().get("customer").get("name").asString())
                .isEqualTo("Removed customer");
    }
}
