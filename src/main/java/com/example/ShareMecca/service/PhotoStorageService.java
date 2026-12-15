package com.example.ShareMecca.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * 写真を保存及び削除するためのサービスクラス
 */
@Service
public class PhotoStorageService {

  private static final long MAX_FILE_SIZE = 5L * 1024 * 1024;

  private final Path imageDirectory;
  private final Path legacyDirectory;

  public PhotoStorageService(
      @Value("${sharemecca.photos.directory}") String imageDirectory,
      @Value("${sharemecca.photos.legacy-directory}") String legacyDirectory) {
    if (imageDirectory.isBlank() || legacyDirectory.isBlank()) {
      throw new IllegalArgumentException("写真の保存先に空のディレクトリは指定できません。");
    }
    this.imageDirectory = Path.of(imageDirectory).toAbsolutePath().normalize();
    this.legacyDirectory = Path.of(legacyDirectory).toAbsolutePath().normalize();
  }

  // 配信では現在の保存先を優先し、旧保存先にある写真も参照する。
  public String[] resourceLocations() {
    return new String[] {directoryUri(imageDirectory), directoryUri(legacyDirectory)};
  }

  private static String directoryUri(Path directory) {
    String uri = directory.toUri().toString();
    return uri.endsWith("/") ? uri : uri + "/";
  }

  // 写真を保存するメソッド
  public String save(MultipartFile photo) throws IOException {
    if (photo == null || photo.isEmpty()) { return null; }

    if (photo.getSize() > MAX_FILE_SIZE) {
      throw new IllegalArgumentException("写真は5MB以内で選択してください。");
    }
    // ファイルの拡張子を検出
    String extension = detectExtension(photo);
    // 保存先ディレクトリを作成(存在しない場合)
    Files.createDirectories(imageDirectory);

    String fileName = UUID.randomUUID() + "." + extension;
    Path destination = imageDirectory.resolve(fileName);
    // ファイルを保存
    try (InputStream input = photo.getInputStream()) {
      Files.copy(input, destination);
    } catch (IOException e) {
      Files.deleteIfExists(destination);
      throw e;
    }

    return "/images/" + fileName;
  }

  // 写真を削除するメソッド
  public void delete(String photoPath) throws IOException {
    if (photoPath == null) { return; }

    if (!photoPath.startsWith("/images/") && !photoPath.startsWith("/uploads/")) {
      throw new IllegalArgumentException("写真の保存先が正しくありません。");
    }

    String fileName = photoPath.substring(photoPath.indexOf('/', 1) + 1);
    if (fileName.isEmpty() || fileName.contains("/") || fileName.contains("\\")
        || fileName.contains(":") || fileName.equals(".") || fileName.equals("..")) {
      throw new IllegalArgumentException("写真の保存先が正しくありません。");
    }

    if (!Files.deleteIfExists(imageDirectory.resolve(fileName))) {
      Files.deleteIfExists(legacyDirectory.resolve(fileName));
    }
  }

  // ファイルの拡張子を検出するメソッド
  private String detectExtension(MultipartFile photo) throws IOException {
    try (InputStream input = photo.getInputStream();
        ImageInputStream imageInput = ImageIO.createImageInputStream(input)) {

      if (imageInput == null) { throw invalidImage(); }
      var readers = ImageIO.getImageReaders(imageInput);

      if (!readers.hasNext()) { throw invalidImage(); }
      ImageReader reader = readers.next();

      try {
        String format = reader.getFormatName();
        if (format.equalsIgnoreCase("PNG")) { return "png"; }
        if (format.equalsIgnoreCase("JPEG")) { return "jpg"; }
        throw invalidImage();
      } finally {
        reader.dispose();
      }
    }
  }

  // 無効な画像形式の例外を生成するメソッド
  private IllegalArgumentException invalidImage() {
    return new IllegalArgumentException("PNGまたはJPEGの写真を選択してください。");
  }
}