package org.dustyroom.notes.be.io;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.plugins.tiff.*;
import javax.xml.stream.*;

final class NotebookXmp {
    private static final String MM = "http://ns.adobe.com/xap/1.0/mm/";
    private static final TIFFTag PACKET = new TIFFTag("XMP", 700, 1 << TIFFTag.TIFF_BYTE);

    private NotebookXmp() {
    }

    static IIOMetadata write(IIOMetadata metadata, UUID id) throws IOException {
        byte[] packet = """
                <x:xmpmeta xmlns:x="adobe:ns:meta/">
                  <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
                    <rdf:Description rdf:about="" xmlns:xmpMM="%s" xmpMM:DocumentID="uuid:%s"/>
                  </rdf:RDF>
                </x:xmpmeta>
                """.formatted(MM, id).getBytes(StandardCharsets.UTF_8);
        TIFFDirectory directory = TIFFDirectory.createFromMetadata(metadata);
        directory.addTIFFField(new TIFFField(PACKET, TIFFTag.TIFF_BYTE, packet.length, packet));
        return directory.getAsMetadata();
    }

    static UUID read(IIOMetadata metadata) throws IOException {
        TIFFField packet = TIFFDirectory.createFromMetadata(metadata).getTIFFField(PACKET.getNumber());
        if (packet == null || packet.getType() != TIFFTag.TIFF_BYTE) {
            return null;
        }
        XMLInputFactory factory = XMLInputFactory.newDefaultFactory();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        try {
            XMLStreamReader xml = factory.createXMLStreamReader(new ByteArrayInputStream(packet.getAsBytes()));
            try {
                while (xml.hasNext()) {
                    if (xml.next() == XMLStreamConstants.START_ELEMENT) {
                        String value = xml.getAttributeValue(MM, "DocumentID");
                        if (MM.equals(xml.getNamespaceURI()) && "DocumentID".equals(xml.getLocalName())) {
                            value = xml.getElementText();
                        }
                        if (value != null) {
                            String uuid = value.strip().replaceFirst("(?i)^(?:urn:uuid:|uuid:|xmp.did:)", "");
                            UUID id = UUID.fromString(uuid);
                            return id.toString().equalsIgnoreCase(uuid) ? id : null;
                        }
                    }
                }
            } finally {
                xml.close();
            }
        } catch (XMLStreamException | IllegalArgumentException ignored) {
            // Foreign or malformed metadata has no usable document ID.
        }
        return null;
    }
}
