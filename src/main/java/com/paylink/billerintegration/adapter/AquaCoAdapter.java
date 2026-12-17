package com.paylink.billerintegration.adapter;

import com.paylink.billerintegration.config.BillerClientProperties;
import com.paylink.shared.contract.BillInquiryCommand;
import com.paylink.shared.contract.BillInquiryResult;
import com.paylink.shared.contract.BillerOutcome;
import com.paylink.shared.contract.BillerPayCommand;
import com.paylink.shared.contract.BillerStatusQuery;
import com.paylink.shared.port.BillerPort;
import java.io.StringReader;
import java.math.BigDecimal;
import java.util.Locale;
import java.util.Map;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

/** AquaCo SOAP/XML biller adapter. */
@Component
public class AquaCoAdapter implements BillerPort {

  public static final String BILLER_CODE = "AQUACO";

  private static final MediaType TEXT_XML_UTF8 = MediaType.parseMediaType("text/xml;charset=UTF-8");

  private final RestClient restClient;
  private final BillerClientProperties properties;

  public AquaCoAdapter(RestClient restClient, BillerClientProperties properties) {
    this.restClient = restClient;
    this.properties = properties;
  }

  @Override
  public String billerCode() {
    return BILLER_CODE;
  }

  @Override
  public BillInquiryResult inquire(BillInquiryCommand command) {
    String accountNumber = extractAccountNumber(command.inputFields());
    String envelope =
        "<soap:Envelope xmlns:soap=\"http://schemas.xmlsoap.org/soap/envelope/\">"
            + "<soap:Body><InquireWaterRequest>"
            + "<accountNumber>"
            + escapeXml(accountNumber)
            + "</accountNumber>"
            + "</InquireWaterRequest></soap:Body></soap:Envelope>";
    try {
      String xml = postSoap(envelope);
      Document doc = parseXml(xml);
      if (hasElement(doc, "Fault")) {
        String faultString = firstText(doc, "faultstring", "AquaCo inquiry rejected");
        return new BillInquiryResult(false, null, null, faultString);
      }
      String amountText = firstText(doc, "amountDue", firstText(doc, "amount", null));
      if (amountText == null || amountText.isBlank()) {
        return new BillInquiryResult(false, null, null, "Missing amount in AquaCo SOAP response");
      }
      String billerRef = firstText(doc, "billerRef", accountNumber);
      return new BillInquiryResult(true, new BigDecimal(amountText.trim()), billerRef, null);
    } catch (Exception ex) {
      return new BillInquiryResult(false, null, null, "AquaCo inquiry failed");
    }
  }

  @Override
  public BillerOutcome pay(BillerPayCommand command) {
    String accountNumber = extractAccountNumber(command.inputFields());
    String envelope =
        "<soap:Envelope xmlns:soap=\"http://schemas.xmlsoap.org/soap/envelope/\">"
            + "<soap:Body><PayWaterRequest>"
            + "<reference>"
            + escapeXml(command.paymentReference())
            + "</reference>"
            + "<accountNumber>"
            + escapeXml(accountNumber)
            + "</accountNumber>"
            + "<amount>"
            + command.amountEgp().toPlainString()
            + "</amount>"
            + "</PayWaterRequest></soap:Body></soap:Envelope>";
    return executeSoapOutcome(envelope, command.paymentReference());
  }

  @Override
  public BillerOutcome queryStatus(BillerStatusQuery query) {
    String envelope =
        "<soap:Envelope xmlns:soap=\"http://schemas.xmlsoap.org/soap/envelope/\">"
            + "<soap:Body><QueryStatusRequest>"
            + "<reference>"
            + escapeXml(query.paymentReference())
            + "</reference>"
            + "</QueryStatusRequest></soap:Body></soap:Envelope>";
    return executeSoapOutcome(envelope, query.paymentReference());
  }

  private BillerOutcome executeSoapOutcome(String envelope, String fallbackRef) {
    try {
      String xml = postSoap(envelope);
      return mapSoapResponse(xml, fallbackRef);
    } catch (HttpClientErrorException ex) {
      return mapSoapErrorBody(ex.getResponseBodyAsString(), ex.getStatusCode().toString());
    } catch (HttpServerErrorException | ResourceAccessException ex) {
      return new BillerOutcome.TimedOut();
    } catch (Exception ex) {
      return new BillerOutcome.TimedOut();
    }
  }

  private String postSoap(String envelope) {
    return restClient
        .post()
        .uri(properties.getAquaco().getUrl())
        .contentType(TEXT_XML_UTF8)
        .body(envelope)
        .retrieve()
        .body(String.class);
  }

  private BillerOutcome mapSoapResponse(String xml, String fallbackRef) throws Exception {
    if (xml == null || xml.isBlank()) {
      return new BillerOutcome.TimedOut();
    }
    Document doc = parseXml(xml);
    if (hasElement(doc, "Fault")) {
      String faultCode = sanitizePlainText(firstText(doc, "faultcode", "SOAP_FAULT"));
      String faultString =
          sanitizePlainText(firstText(doc, "faultstring", "AquaCo returned a SOAP fault"));
      return new BillerOutcome.Refused(faultCode, faultString);
    }
    String status = firstText(doc, "status", "").trim().toUpperCase(Locale.ROOT);
    if ("PAID".equals(status) || "SUCCESS".equals(status) || "COMPLETED".equals(status)) {
      String ref = firstText(doc, "billerRef", fallbackRef);
      return new BillerOutcome.Confirmed(sanitizePlainText(ref));
    }
    if ("FAILED".equals(status) || "REFUSED".equals(status)) {
      String reason = sanitizePlainText(firstText(doc, "error", "SOAP_REFUSED"));
      return new BillerOutcome.Refused(reason, reason);
    }
    return new BillerOutcome.TimedOut();
  }

  private BillerOutcome mapSoapErrorBody(String xml, String fallbackCode) {
    try {
      if (xml != null && !xml.isBlank()) {
        return mapSoapResponse(xml, fallbackCode);
      }
    } catch (Exception ignored) {
      // Fall back to HTTP code if error body is not valid SOAP XML.
    }
    return new BillerOutcome.Refused(fallbackCode, "AquaCo refused payment");
  }

  private static Document parseXml(String xml) throws Exception {
    DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
    factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
    factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
    factory.setNamespaceAware(true);
    return factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
  }

  private static boolean hasElement(Document doc, String localName) {
    return doc.getElementsByTagNameNS("*", localName).getLength() > 0
        || doc.getElementsByTagName(localName).getLength() > 0;
  }

  private static String firstText(Document doc, String localName, String defaultValue) {
    NodeList nodes = doc.getElementsByTagNameNS("*", localName);
    if (nodes.getLength() == 0) {
      nodes = doc.getElementsByTagName(localName);
    }
    if (nodes.getLength() == 0) {
      return defaultValue;
    }
    String text = nodes.item(0).getTextContent();
    return (text == null || text.isBlank()) ? defaultValue : text.trim();
  }

  private static String sanitizePlainText(String value) {
    return value == null ? "" : value.replace("<", "").replace(">", "").trim();
  }

  private static String extractAccountNumber(Map<String, String> inputFields) {
    if (inputFields == null || inputFields.isEmpty()) {
      return "";
    }
    if (inputFields.containsKey("accountNumber")) {
      return inputFields.get("accountNumber");
    }
    if (inputFields.containsKey("meterNumber")) {
      return inputFields.get("meterNumber");
    }
    return inputFields.values().iterator().next();
  }

  private static String escapeXml(String value) {
    if (value == null) {
      return "";
    }
    return value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;");
  }
}
