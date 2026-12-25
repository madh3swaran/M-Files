import java.io.*;
import java.util.*;
import java.util.zip.*;

/**
 * Pure-Java 4-byte ZIP aligner (equivalent to Android zipalign -p 4) for resources.arsc & STORED entries.
 */
public class ZipAlign {
    static class CountingOut extends FilterOutputStream {
        long count = 0;
        CountingOut(OutputStream out) { super(out); }
        @Override public void write(int b) throws IOException { out.write(b); count++; }
        @Override public void write(byte[] b, int off, int len) throws IOException { out.write(b, off, len); count += len; }
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            System.err.println("Usage: ZipAlign <in.apk> <out.apk>");
            System.exit(1);
        }
        File inFile = new File(args[0]);
        File outFile = new File(args[1]);
        CountingOut cout = new CountingOut(new BufferedOutputStream(new FileOutputStream(outFile)));
        try (ZipFile zf = new ZipFile(inFile);
             ZipOutputStream zos = new ZipOutputStream(cout)) {
            Enumeration<? extends ZipEntry> entries = zf.entries();
            byte[] buf = new byte[32768];
            while (entries.hasMoreElements()) {
                ZipEntry inEntry = entries.nextElement();
                ZipEntry outEntry = new ZipEntry(inEntry.getName());
                outEntry.setTime(inEntry.getTime());
                if (inEntry.getMethod() == ZipEntry.STORED) {
                    outEntry.setMethod(ZipEntry.STORED);
                    outEntry.setSize(inEntry.getSize());
                    outEntry.setCompressedSize(inEntry.getSize());
                    outEntry.setCrc(inEntry.getCrc());
                    byte[] nameBytes = inEntry.getName().getBytes("UTF-8");
                    long headerLen = 30 + nameBytes.length;
                    int extraLen = inEntry.getExtra() != null ? inEntry.getExtra().length : 0;
                    int pad = (int) ((4 - ((cout.count + headerLen + extraLen) % 4)) % 4);
                    if (pad > 0 || extraLen > 0) {
                        byte[] newExtra = new byte[extraLen + pad];
                        if (inEntry.getExtra() != null) {
                            System.arraycopy(inEntry.getExtra(), 0, newExtra, 0, extraLen);
                        }
                        outEntry.setExtra(newExtra);
                    }
                } else {
                    outEntry.setMethod(ZipEntry.DEFLATED);
                }
                zos.putNextEntry(outEntry);
                try (InputStream is = zf.getInputStream(inEntry)) {
                    int n;
                    while ((n = is.read(buf)) > 0) zos.write(buf, 0, n);
                }
                zos.closeEntry();
            }
        }
    }
}
