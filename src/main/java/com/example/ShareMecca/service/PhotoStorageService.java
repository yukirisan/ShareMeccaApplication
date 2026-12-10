package com.example.ShareMecca.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class PhotoStorageService {

  private static final long MAX_FILE_SIZE = 5L * 1024 * 1024;

  private final Path imageDirectory =
      Path.of("src", "main", "resources", "static", "images").toAbsolutePath().normalize();

  public String save(MultipartFile photo) throws IOException {
    if (photo == null || photo.isEmpty()) {
      return null;
    }

    if (photo.getSize() > MAX_FILE_SIZE) {
      throw new IllegalArgumentException("写真は5MB以内で選択してください。");
    }

    String extension = detectExtension(photo);

    Files.createDirectories(imageDirectory);

    String fileName = UUID.randomUUID() + "." + extension;
    Path destination = imageDirectory.resolve(fileName);

    try (InputStream input = photo.getInputStream()) {
      Files.copy(input, destination);
    } catch (IOException e) {
      Files.deleteIfExists(destination);
      throw e;
    }

    return "/images/" + fileName;
  }

  public void delete(String photoPath) throws IOException {
    if (photoPath == null) {
      return;
    }

    if (!photoPath.startsWith("/images/") && !photoPath.startsWith("/uploads/")) {
      throw new IllegalArgumentException("写真の保存先が正しくありません。");
    }

    String fileName = photoPath.substring(photoPath.lastIndexOf('/') + 1);
    Path destination = imageDirectory.resolve(fileName).normalize();

    if (!destination.getParent().equals(imageDirectory)) {
      throw new IllegalArgumentException("写真の保存先が正しくありません。");
    }

    Files.deleteIfExists(destination);
  }

  private String detectExtension(MultipartFile photo) throws IOException {
    try (InputStream input = photo.getInputStream();
        ImageInputStream imageInput = ImageIO.createImageInputStream(input)) {

      if (imageInput == null) {
        throw invalidImage();
      }

      var readers = ImageIO.getImageReaders(imageInput);

      if (!readers.hasNext()) {
        throw invalidImage();
      }

      ImageReader reader = readers.next();

      try {
        String format = reader.getFormatName();

        if (format.equalsIgnoreCase("PNG")) {
          return "png";
        }

        if (format.equalsIgnoreCase("JPEG")) {
          return "jpg";
        }

        throw invalidImage();
      } finally {
        reader.dispose();
      }
    }
  }

  private IllegalArgumentException invalidImage() {
    return new IllegalArgumentException("PNGまたはJPEGの写真を選択してください。");
  }
}
