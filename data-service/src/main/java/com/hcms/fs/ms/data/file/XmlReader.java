package com.hcms.fs.ms.data.file;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/**
 * Reads records such as doctor inside doctors, or several such groups inside one element. The values are
 * elements or attributes.
 */
final class XmlReader {

    private XmlReader() {
    }

    static List<DataFile> read(byte[] content, Clock clock)
            throws ParserConfigurationException, IOException, SAXException {
        var factory = DocumentBuilderFactory.newInstance();
        // A document type could make the server read its own files or fill its memory.
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        factory.setNamespaceAware(true);
        var builder = factory.newDocumentBuilder();
        // Otherwise it prints problems to the console too.
        builder.setErrorHandler(new DefaultHandler());
        Element root = builder.parse(new ByteArrayInputStream(content)).getDocumentElement();

        List<Element> children = children(root);
        if (!children.isEmpty() && children.stream().allMatch(XmlReader::isGroup)) {
            return children.stream().map(group -> table(group, clock)).toList();
        }
        return List.of(table(root, clock));
    }

    /** True if it holds records and not values. */
    private static boolean isGroup(Element element) {
        return children(element).stream().anyMatch(c -> !children(c).isEmpty() || c.hasAttributes());
    }

    private static DataFile table(Element group, Clock clock) {
        var file = new DataFile(group.getLocalName(), clock);
        int number = 0;
        for (Element record : children(group)) {
            var fields = file.record("Record " + ++number);
            var attributes = record.getAttributes();
            for (int i = 0; i < attributes.getLength(); i++) {
                Node attribute = attributes.item(i);
                // Those with a namespace, such as xmlns, are about the XML itself.
                if (attribute.getNamespaceURI() == null) {
                    fields.put(attribute.getNodeName(), attribute.getNodeValue());
                }
            }
            for (Element value : children(record)) {
                fields.put(value.getLocalName(), children(value).isEmpty() ? value.getTextContent() : null);
            }
            fields.done();
        }
        return file;
    }

    private static List<Element> children(Element parent) {
        List<Element> found = new ArrayList<>();
        for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n instanceof Element element) {
                found.add(element);
            }
        }
        return found;
    }
}
