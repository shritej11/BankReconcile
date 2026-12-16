package com.bankreconcile.util;

import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import org.springframework.web.multipart.MultipartFile;

import com.bankreconcile.exception.InvalidFileException;

public final class FileHashUtil{
    private FileHashUtil(){

    }

    public static String calculateHash(MultipartFile file){
        try(InputStream inputStream = file.getInputStream()){
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[8192];
            int bytesRead;
            while((bytesRead = inputStream.read(buffer)) != -1){
                digest.update(buffer,0,bytesRead);
            }
            byte[] hashBytes = digest.digest();

           return HexFormat.of().formatHex(hashBytes); 

        }catch(IOException e){
            throw new InvalidFileException("Unable to read uploaded file");
        }catch(NoSuchAlgorithmException e){
            throw new IllegalStateException("SHA-256 algorithm unavailable" , e);
        }
        
    }
}