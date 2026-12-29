package com.mfiles.app.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.crypto.Cipher;
import javax.crypto.CipherInputStream;
import javax.crypto.CipherOutputStream;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import org.json.JSONObject;

/**
 * On-device End-to-End Encryption (E2EE) vault engine using AES-256-GCM,
 * PBKDF2WithHmacSHA256 (100k iterations), and AndroidKeyStore for Biometric unlock.
 */
public class VaultCrypto {
    private static final String PREF_VAULT = "mfiles_e2ee_vault";
    private static final String KEY_SALT = "pwd_salt";
    private static final String KEY_WRAPPED_DEK = "wrapped_dek";
    private static final String KEY_WRAPPED_IV = "wrapped_iv";
    private static final String KEY_BIO_DEK = "bio_dek";
    private static final String KEY_BIO_IV = "bio_iv";
    private static final String KS_ALIAS = "mfiles_vault_ks_key";

    private static SecretKey activeDek = null;

    public static class VaultEntry {
        public final File vaultFile;
        public final String name;
        public final String originalPath;
        public final long size;
        public final long hiddenAt;

        public VaultEntry(File vaultFile, String name, String originalPath, long size, long hiddenAt) {
            this.vaultFile = vaultFile;
            this.name = name;
            this.originalPath = originalPath;
            this.size = size;
            this.hiddenAt = hiddenAt;
        }
    }

    public static boolean isVaultSetup(Context ctx) {
        return ctx.getSharedPreferences(PREF_VAULT, Context.MODE_PRIVATE).contains(KEY_WRAPPED_DEK);
    }

    public static boolean isUnlocked() {
        return activeDek != null;
    }

    public static void lock() {
        activeDek = null;
    }

    public static File getVaultDir(Context ctx) {
        File dir = new File(ctx.getExternalFilesDir(null), ".MFiles_Vault");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public static boolean setupVault(Context ctx, String password) {
        try {
            SecureRandom rng = new SecureRandom();
            byte[] salt = new byte[16];
            rng.nextBytes(salt);

            byte[] dekBytes = new byte[32]; // 256-bit AES DEK
            rng.nextBytes(dekBytes);
            SecretKey dek = new SecretKeySpec(dekBytes, "AES");

            SecretKey kek = deriveKek(password, salt);
            byte[] iv = new byte[12];
            rng.nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, kek, new GCMParameterSpec(128, iv));
            byte[] wrapped = c.doFinal(dekBytes);

            SharedPreferences.Editor ed = ctx.getSharedPreferences(PREF_VAULT, Context.MODE_PRIVATE).edit();
            ed.putString(KEY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP));
            ed.putString(KEY_WRAPPED_IV, Base64.encodeToString(iv, Base64.NO_WRAP));
            ed.putString(KEY_WRAPPED_DEK, Base64.encodeToString(wrapped, Base64.NO_WRAP));

            // Also wrap DEK with AndroidKeyStore for Biometric (Fingerprint/Face) unlock
            try {
                SecretKey ksKey = getOrCreateKeystoreKey();
                Cipher bioCipher = Cipher.getInstance("AES/GCM/NoPadding");
                bioCipher.init(Cipher.ENCRYPT_MODE, ksKey);
                byte[] bioWrapped = bioCipher.doFinal(dekBytes);
                ed.putString(KEY_BIO_IV, Base64.encodeToString(bioCipher.getIV(), Base64.NO_WRAP));
                ed.putString(KEY_BIO_DEK, Base64.encodeToString(bioWrapped, Base64.NO_WRAP));
            } catch (Exception ignored) {
            }

            ed.apply();
            activeDek = dek;
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean unlockWithPassword(Context ctx, String password) {
        try {
            SharedPreferences sp = ctx.getSharedPreferences(PREF_VAULT, Context.MODE_PRIVATE);
            byte[] salt = Base64.decode(sp.getString(KEY_SALT, ""), Base64.NO_WRAP);
            byte[] iv = Base64.decode(sp.getString(KEY_WRAPPED_IV, ""), Base64.NO_WRAP);
            byte[] wrapped = Base64.decode(sp.getString(KEY_WRAPPED_DEK, ""), Base64.NO_WRAP);

            SecretKey kek = deriveKek(password, salt);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, kek, new GCMParameterSpec(128, iv));
            byte[] dekBytes = c.doFinal(wrapped);
            activeDek = new SecretKeySpec(dekBytes, "AES");
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean unlockWithBiometrics(Context ctx) {
        try {
            SharedPreferences sp = ctx.getSharedPreferences(PREF_VAULT, Context.MODE_PRIVATE);
            if (!sp.contains(KEY_BIO_DEK)) return false;
            byte[] iv = Base64.decode(sp.getString(KEY_BIO_IV, ""), Base64.NO_WRAP);
            byte[] wrapped = Base64.decode(sp.getString(KEY_BIO_DEK, ""), Base64.NO_WRAP);
            SecretKey ksKey = getOrCreateKeystoreKey();
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, ksKey, new GCMParameterSpec(128, iv));
            byte[] dekBytes = c.doFinal(wrapped);
            activeDek = new SecretKeySpec(dekBytes, "AES");
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static SecretKey deriveKek(String password, byte[] salt) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, 100000, 256);
        SecretKeyFactory f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
        return new SecretKeySpec(f.generateSecret(spec).getEncoded(), "AES");
    }

    private static SecretKey getOrCreateKeystoreKey() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (ks.containsAlias(KS_ALIAS)) {
            return ((KeyStore.SecretKeyEntry) ks.getEntry(KS_ALIAS, null)).getSecretKey();
        }
        KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        kg.init(new KeyGenParameterSpec.Builder(
                KS_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return kg.generateKey();
    }

    public static int encryptAnyToVault(Context ctx, File src) {
        if (activeDek == null || src == null || !src.exists()) return 0;
        if (src.isDirectory()) {
            int count = 0;
            File[] children = src.listFiles();
            if (children != null) {
                for (File ch : children) count += encryptAnyToVault(ctx, ch);
            }
            src.delete();
            return count;
        }
        return encryptFileToVault(ctx, src) ? 1 : 0;
    }

    public static boolean encryptFileToVault(Context ctx, File src) {
        if (activeDek == null || src == null || !src.exists() || src.isDirectory()) return false;
        File outFile = new File(getVaultDir(ctx), UUID.randomUUID().toString() + ".mvault");
        try {
            SecureRandom rng = new SecureRandom();
            byte[] metaIv = new byte[12];
            byte[] dataIv = new byte[12];
            rng.nextBytes(metaIv);
            rng.nextBytes(dataIv);

            JSONObject meta = new JSONObject();
            meta.put("name", src.getName());
            meta.put("orig", src.getAbsolutePath());
            meta.put("size", src.length());
            meta.put("time", System.currentTimeMillis());
            byte[] metaPlain = meta.toString().getBytes(StandardCharsets.UTF_8);

            Cipher metaCipher = Cipher.getInstance("AES/GCM/NoPadding");
            metaCipher.init(Cipher.ENCRYPT_MODE, activeDek, new GCMParameterSpec(128, metaIv));
            byte[] metaEnc = metaCipher.doFinal(metaPlain);

            Cipher dataCipher = Cipher.getInstance("AES/GCM/NoPadding");
            dataCipher.init(Cipher.ENCRYPT_MODE, activeDek, new GCMParameterSpec(128, dataIv));

            try (DataOutputStream dos = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(outFile)))) {
                dos.writeInt(0x4D564C54); // Magic "MVLT"
                dos.write(metaIv);
                dos.writeInt(metaEnc.length);
                dos.write(metaEnc);
                dos.write(dataIv);

                byte[] buf = new byte[32768];
                try (BufferedInputStream bis = new BufferedInputStream(new FileInputStream(src));
                     CipherOutputStream cos = new CipherOutputStream(dos, dataCipher)) {
                    int len;
                    while ((len = bis.read(buf)) > 0) cos.write(buf, 0, len);
                }
            }

            FileUtils.deleteNative(ctx, src, null, new int[]{0}, 1);
            return true;
        } catch (Exception e) {
            outFile.delete();
            return false;
        }
    }

    public static List<VaultEntry> listVaultEntries(Context ctx) {
        List<VaultEntry> list = new ArrayList<>();
        if (activeDek == null) return list;
        File[] files = getVaultDir(ctx).listFiles();
        if (files == null) return list;
        for (File f : files) {
            if (!f.getName().endsWith(".mvault")) continue;
            try (DataInputStream dis = new DataInputStream(new BufferedInputStream(new FileInputStream(f)))) {
                int magic = dis.readInt();
                if (magic != 0x4D564C54) continue;
                byte[] metaIv = new byte[12];
                dis.readFully(metaIv);
                int metaLen = dis.readInt();
                byte[] metaEnc = new byte[metaLen];
                dis.readFully(metaEnc);

                Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
                c.init(Cipher.DECRYPT_MODE, activeDek, new GCMParameterSpec(128, metaIv));
                JSONObject meta = new JSONObject(new String(c.doFinal(metaEnc), StandardCharsets.UTF_8));
                list.add(new VaultEntry(
                        f,
                        meta.getString("name"),
                        meta.optString("orig", ""),
                        meta.optLong("size", f.length()),
                        meta.optLong("time", f.lastModified())
                ));
            } catch (Exception ignored) {
            }
        }
        return list;
    }

    public static boolean decryptEntryToFile(VaultEntry entry, File destFile) {
        if (activeDek == null || entry == null || !entry.vaultFile.exists()) return false;
        try (DataInputStream dis = new DataInputStream(new BufferedInputStream(new FileInputStream(entry.vaultFile)))) {
            int magic = dis.readInt();
            if (magic != 0x4D564C54) return false;
            byte[] metaIv = new byte[12];
            dis.readFully(metaIv);
            int metaLen = dis.readInt();
            dis.skipBytes(metaLen);
            byte[] dataIv = new byte[12];
            dis.readFully(dataIv);

            Cipher dataCipher = Cipher.getInstance("AES/GCM/NoPadding");
            dataCipher.init(Cipher.DECRYPT_MODE, activeDek, new GCMParameterSpec(128, dataIv));

            File parent = destFile.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();

            byte[] buf = new byte[32768];
            try (CipherInputStream cis = new CipherInputStream(dis, dataCipher);
                 BufferedOutputStream bos = new BufferedOutputStream(new FileOutputStream(destFile))) {
                int len;
                while ((len = cis.read(buf)) > 0) bos.write(buf, 0, len);
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
