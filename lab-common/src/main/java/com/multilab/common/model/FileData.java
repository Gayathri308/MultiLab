package com.multilab.common.model;

import java.io.Serializable;

public class FileData implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String fileName;
    private byte[] fileContent;
    private boolean shouldInstall;

    public FileData(String fileName, byte[] fileContent) {
        this(fileName, fileContent, false);
    }

    public FileData(String fileName, byte[] fileContent, boolean shouldInstall) {
        this.fileName = fileName;
        this.fileContent = fileContent;
        this.shouldInstall = shouldInstall;
    }

    public String getFileName() {
        return fileName;
    }

    public byte[] getFileContent() {
        return fileContent;
    }

    public boolean isShouldInstall() {
        return shouldInstall;
    }
}
