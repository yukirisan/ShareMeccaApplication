package com.example.ShareMecca.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * 場所の情報を表すためのフォームデータを保持するDTO（Data Transfer Object）
 */
public class PlaceForm {
  private String title = "";
  private String comment = "";
  private String externalUrl = "";
  private List<Long> locationIds = new ArrayList<>();
  private List<String> latitudes = new ArrayList<>();
  private List<String> longitudes = new ArrayList<>();
  private List<Long> removePhotoIds = new ArrayList<>();

  // Getter
  public String getTitle() { return title; }
  public String getComment() { return comment; }
  public String getExternalUrl() { return externalUrl; }
  public List<Long> getLocationIds() { return locationIds; }
  public List<String> getLatitudes() { return latitudes; }
  public List<String> getLongitudes() { return longitudes; }
  public List<Long> getRemovePhotoIds() { return removePhotoIds; }

  // Setter
  public void setTitle(String value) { title = value; }
  public void setComment(String value) { comment = value; }
  public void setExternalUrl(String value) { externalUrl = value; }
  public void setLocationIds(List<Long> value) { locationIds = value; }
  public void setLatitudes(List<String> value) { latitudes = value; }
  public void setLongitudes(List<String> value) { longitudes = value; }
  public void setRemovePhotoIds(List<Long> value) { removePhotoIds = value; }
}