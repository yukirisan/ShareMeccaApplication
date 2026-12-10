package com.example.ShareMecca.dto;

import java.util.ArrayList;
import java.util.List;

// Springのフォームバインド用。並行する緯度・経度を同じ添字で扱う。
public class PlaceForm {
  private String title = "";
  private String comment = "";
  private String externalUrl = "";
  private List<Long> locationIds = new ArrayList<>();
  private List<String> latitudes = new ArrayList<>();
  private List<String> longitudes = new ArrayList<>();
  private List<Long> removePhotoIds = new ArrayList<>();

  public String getTitle() {
    return title;
  }

  public void setTitle(String value) {
    title = value;
  }

  public String getComment() {
    return comment;
  }

  public void setComment(String value) {
    comment = value;
  }

  public String getExternalUrl() {
    return externalUrl;
  }

  public void setExternalUrl(String value) {
    externalUrl = value;
  }

  public List<Long> getLocationIds() {
    return locationIds;
  }

  public void setLocationIds(List<Long> value) {
    locationIds = value;
  }

  public List<String> getLatitudes() {
    return latitudes;
  }

  public void setLatitudes(List<String> value) {
    latitudes = value;
  }

  public List<String> getLongitudes() {
    return longitudes;
  }

  public void setLongitudes(List<String> value) {
    longitudes = value;
  }

  public List<Long> getRemovePhotoIds() {
    return removePhotoIds;
  }

  public void setRemovePhotoIds(List<Long> value) {
    removePhotoIds = value;
  }
}
