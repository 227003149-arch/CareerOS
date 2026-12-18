package com.careeros.resume;

import com.careeros.common.Workspace;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.HexFormat;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.pdfparser.PDFParser;
import org.apache.pdfbox.text.PDFTextStripper;

final class PdfDocuments {
    private PdfDocuments() {}

    static String checksum(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    static String parse(byte[] data, boolean extract) {
        if (data.length<10 || !new String(data,0,5,StandardCharsets.US_ASCII).equals("%PDF-"))
            throw Workspace.invalid("Missing PDF signature.");
        try (var input = new RandomAccessReadBuffer(data);
             var pdf = new PDFParser(input).parse(false)) {
            if (pdf.isEncrypted() || pdf.getNumberOfPages()<1 || pdf.getNumberOfPages()>25)
                throw new IOException();
            if (!extract) return "";
            var text = new StringBuilder();
            new PDFTextStripper().writeText(pdf,new Writer() {
                @Override public void write(char[] chars, int start, int length) throws IOException {
                    if (text.length()+length>100000) throw new IOException();
                    text.append(chars,start,length);
                }
                @Override public void flush() {}
                @Override public void close() {}
            });
            return text.toString().strip();
        } catch (IOException | RuntimeException e) {
            throw Workspace.invalid("Use a readable, unencrypted PDF with at most 25 pages and 100,000 text characters.");
        }
    }
}
