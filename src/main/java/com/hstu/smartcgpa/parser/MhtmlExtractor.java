package com.hstu.smartcgpa.parser;

import com.hstu.smartcgpa.exception.MyInfoParseException;
import org.apache.james.mime4j.dom.Body;
import org.apache.james.mime4j.dom.Entity;
import org.apache.james.mime4j.dom.Message;
import org.apache.james.mime4j.dom.Multipart;
import org.apache.james.mime4j.dom.SingleBody;
import org.apache.james.mime4j.message.DefaultMessageBuilder;
import org.apache.james.mime4j.stream.MimeConfig;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Component
public class MhtmlExtractor {

    /**
     * Extracts the primary HTML document from an MHT/MHTML MIME archive using Apache Mime4j.
     */
    public String extractHtml(byte[] mhtmlBytes) {
        if (mhtmlBytes == null || mhtmlBytes.length == 0) {
            throw new MyInfoParseException("Uploaded MHT/MHTML file is empty.");
        }

        MimeConfig config = MimeConfig.custom()
                .setMaxLineLen(-1)
                .setMaxHeaderLen(-1)
                .setMaxHeaderCount(2000)
                .build();

        DefaultMessageBuilder builder = new DefaultMessageBuilder();
        builder.setMimeEntityConfig(config);

        Message message = null;
        try {
            message = builder.parseMessage(new ByteArrayInputStream(mhtmlBytes));
            List<String> htmlCandidates = new ArrayList<>();
            collectHtmlParts(message, htmlCandidates);

            if (htmlCandidates.isEmpty()) {
                throw new MyInfoParseException("No text/html content was found inside the uploaded MHT/MHTML archive.");
            }

            return htmlCandidates.stream()
                    .filter(html -> html.contains("panel") && html.contains("Course Code"))
                    .findFirst()
                    .orElse(htmlCandidates.get(0));
        } catch (IOException e) {
            throw new MyInfoParseException("Failed to read MHT/MHTML MIME archive: " + e.getMessage());
        } finally {
            if (message != null) {
                message.dispose();
            }
        }
    }

    private void collectHtmlParts(Entity entity, List<String> htmlParts) throws IOException {
        if (entity == null) {
            return;
        }
        Body body = entity.getBody();
        if (body instanceof Multipart multipart) {
            for (Entity part : multipart.getBodyParts()) {
                collectHtmlParts(part, htmlParts);
            }
            return;
        }

        String mimeType = entity.getMimeType();
        if (mimeType != null && "text/html".equalsIgnoreCase(mimeType.trim()) && body instanceof SingleBody singleBody) {
            Charset charset = resolveCharset(entity.getCharset());
            try (InputStream in = singleBody.getInputStream()) {
                byte[] decoded = in.readAllBytes();
                htmlParts.add(new String(decoded, charset));
            }
        }
    }

    private Charset resolveCharset(String charsetName) {
        if (charsetName == null || charsetName.isBlank()) {
            return StandardCharsets.UTF_8;
        }
        try {
            return Charset.forName(charsetName.trim());
        } catch (Exception ex) {
            return StandardCharsets.UTF_8;
        }
    }
}
