package org.dustyroom.notes.be.io;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.UUID;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.plugins.tiff.*;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.*;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.dustyroom.notes.be.models.NotebookInfo;
import org.dustyroom.notes.be.models.NotebookCover;
import org.w3c.dom.*;
import org.xml.sax.SAXException;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class NotebookXmp {
    private static final String NOTES = "https://github.com/Saivrem/yonaka-notes/ns/1.0/";
    static final int TAG = 700;
    private static final String MM = "http://ns.adobe.com/xap/1.0/mm/";
    private static final String RDF = "http://www.w3.org/1999/02/22-rdf-syntax-ns#";
    private static final String DC = "http://purl.org/dc/elements/1.1/";
    private static final TIFFTag PACKET = new TIFFTag("XMP", TAG, 1 << TIFFTag.TIFF_BYTE);

    static IIOMetadata write(IIOMetadata metadata, NotebookInfo info) throws IOException {
        byte[] bytes = update(null, info);
        TIFFDirectory directory = TIFFDirectory.createFromMetadata(metadata);
        directory.addTIFFField(new TIFFField(PACKET, TIFFTag.TIFF_BYTE, bytes.length, bytes));
        return directory.getAsMetadata();
    }

    private static Document parse(byte[] bytes) throws IOException {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newDefaultNSInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            DocumentBuilder builder = factory.newDocumentBuilder();
            if (bytes != null) {
                return builder.parse(new ByteArrayInputStream(bytes));
            }
            Document doc = builder.newDocument();
            Element root = doc.createElementNS("adobe:ns:meta/", "x:xmpmeta");
            doc.appendChild(root);
            root.appendChild(doc.createElementNS(RDF, "rdf:RDF"));
            return doc;
        } catch (SAXException | ParserConfigurationException failure) {
            throw new IOException("Invalid TIFF XMP metadata", failure);
        }
    }

    static NotebookInfo read(IIOMetadata metadata) throws IOException {
        TIFFField field = TIFFDirectory.createFromMetadata(metadata).getTIFFField(TAG);
        if (field != null && field.getType() == TIFFTag.TIFF_BYTE) {
            try {
                Document doc = parse(field.getAsBytes());
                String value = property(doc, MM, "DocumentID");
                UUID id = null;
                try {
                    String raw = value.strip().replaceFirst("(?i)^(?:urn:uuid:|uuid:|xmp.did:)", "");
                    UUID parsed = UUID.fromString(raw);
                    if (parsed.toString().equalsIgnoreCase(raw)) {
                        id = parsed;
                    }
                } catch (IllegalArgumentException ignored) {
                    // Foreign XMP can contain text without a document UUID.
                }
                return new NotebookInfo(id, property(doc, DC, "title"), property(doc, DC, "description"),
                        NotebookCover.fromId(property(doc, NOTES, "Cover")));
            } catch (IOException ignored) {
                // A malformed optional XMP packet must not prevent opening the raster.
            }
        }
        return new NotebookInfo(null, "", "");
    }

    private static String property(Document doc, String namespace, String name) {
        Element element = (Element) doc.getElementsByTagNameNS(namespace, name).item(0);
        if (element != null) {
            NodeList alternatives = element.getElementsByTagNameNS(RDF, "li");
            for (int i = 0; i < alternatives.getLength(); i++) {
                Element item = (Element) alternatives.item(i);
                if ("x-default".equals(item.getAttributeNS(XMLConstants.XML_NS_URI, "lang"))) {
                    return item.getTextContent();
                }
            }
            return alternatives.getLength() == 0 ? element.getTextContent() : alternatives.item(0).getTextContent();
        }
        NodeList descriptions = doc.getElementsByTagNameNS(RDF, "Description");
        for (int i = 0; i < descriptions.getLength(); i++) {
            Element description = (Element) descriptions.item(i);
            if (description.hasAttributeNS(namespace, name)) {
                return description.getAttributeNS(namespace, name);
            }
        }
        return "";
    }

    static byte[] update(byte[] previous, NotebookInfo info) throws IOException {
        Document doc = parse(previous);
        Element rdf = (Element) doc.getElementsByTagNameNS(RDF, "RDF").item(0);
        if (rdf == null) {
            throw new IOException("Missing RDF in TIFF metadata");
        }
        Element subject = (Element) rdf.getElementsByTagNameNS(RDF, "Description").item(0);
        if (subject == null) {
            subject = doc.createElementNS(RDF, "rdf:Description");
            subject.setAttributeNS(RDF, "rdf:about", "");
            rdf.appendChild(subject);
        }
        Element oldId = (Element) doc.getElementsByTagNameNS(MM, "DocumentID").item(0);
        if (oldId != null) {
            oldId.setTextContent("uuid:" + info.getId());
        } else {
            subject.setAttributeNS(MM, "xmpMM:DocumentID", "uuid:" + info.getId());
        }
        Element oldCover = (Element) doc.getElementsByTagNameNS(NOTES, "Cover").item(0);
        if (oldCover != null) {
            oldCover.setTextContent(info.getCover().id());
        } else {
            subject.setAttributeNS(NOTES, "yn:Cover", info.getCover().id());
        }
        setText(doc, subject, "title", info.getTitle());
        setText(doc, subject, "description", info.getDescription());
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Transformer transformer = TransformerFactory.newDefaultInstance().newTransformer();
            transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
            transformer.transform(new DOMSource(doc), new StreamResult(out));
            return out.toByteArray();
        } catch (TransformerException failure) {
            throw new IOException("Could not write TIFF metadata", failure);
        }
    }

    private static void setText(Document doc, Element subject, String name, String value) {
        subject.removeAttributeNS(DC, name);
        Element field = (Element) doc.getElementsByTagNameNS(DC, name).item(0);
        if (field == null) {
            field = doc.createElementNS(DC, "dc:" + name);
            subject.appendChild(field);
        }
        Element alt = (Element) field.getElementsByTagNameNS(RDF, "Alt").item(0);
        if (alt == null) {
            field.setTextContent("");
            alt = doc.createElementNS(RDF, "rdf:Alt");
            field.appendChild(alt);
        }
        NodeList items = alt.getElementsByTagNameNS(RDF, "li");
        for (int i = 0; i < items.getLength(); i++) {
            Element item = (Element) items.item(i);
            if ("x-default".equals(item.getAttributeNS(XMLConstants.XML_NS_URI, "lang"))) {
                item.setTextContent(value);
                return;
            }
        }
        Element item = doc.createElementNS(RDF, "rdf:li");
        item.setAttributeNS(XMLConstants.XML_NS_URI, "xml:lang", "x-default");
        item.setTextContent(value);
        alt.insertBefore(item, alt.getFirstChild());
    }
}
