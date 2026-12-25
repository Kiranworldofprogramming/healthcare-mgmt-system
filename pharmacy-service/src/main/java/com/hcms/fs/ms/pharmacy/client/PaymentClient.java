package com.hcms.fs.ms.pharmacy.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.hcms.fs.ms.pharmacy.AppException;
import com.hcms.fs.ms.pharmacy.client.ServiceHttp.Response;
import com.hcms.fs.ms.pharmacy.sale.Sale;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/** Bills sales through payment-service, which takes cash, card and UPI. */
public class PaymentClient {

    private static final int MAX_DESCRIPTION = 200;

    private final ServiceHttp http;
    private final String url;

    public PaymentClient(ServiceHttp http, String url) {
        this.http = http;
        this.url = url;
    }

    /** Does nothing if the sale already has a bill. */
    public void createBill(Sale sale, String token) {
        String items = "Medicines: " + sale.lines().stream()
                .map(line -> line.quantity() + " x " + line.medicine())
                .collect(Collectors.joining(", "));
        Map<String, Object> bill = new LinkedHashMap<>();
        bill.put("saleId", sale.id());
        bill.put("patientName", sale.patientName());
        bill.put("patientEmail", sale.patientEmail());
        bill.put("doctorName", sale.doctorName());
        bill.put("description", items.length() <= MAX_DESCRIPTION
                ? items
                : items.substring(0, MAX_DESCRIPTION - 3) + "...");
        bill.put("amount", sale.total());
        call("POST", "/medicines", token, bill);
    }

    public boolean isPaid(String saleId, String token) {
        return "PAID".equals(findBill(saleId, token).path("status").asText());
    }

    /** Fails if the bill has been paid. */
    public void cancelBill(String saleId, String token) {
        JsonNode bill = findBill(saleId, token);
        if (bill.hasNonNull("id")) {
            call("POST", "/" + bill.path("id").asText() + "/cancel", token, null);
        }
    }

    /** The sale's bill, or an empty answer if it has none or it was cancelled. */
    private JsonNode findBill(String saleId, String token) {
        return call("GET", "/medicines/" + saleId, token, null).path("data");
    }

    private JsonNode call(String method, String path, String token, Object body) {
        Response response = http.send(method, url + path, token, body);
        if (response.status() == 409) {
            throw AppException.conflict(response.message());
        }
        if (!response.ok()) {
            throw ServiceHttp.unavailable(url + path, response.status());
        }
        return response.body();
    }
}
