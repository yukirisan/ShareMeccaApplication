package com.example.ShareMecca.controller;

import com.example.ShareMecca.dto.PlaceForm;
import com.example.ShareMecca.dto.PlaceView;
import com.example.ShareMecca.service.PhotoStorageService;
import com.example.ShareMecca.service.PortalService;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

@Controller
@RequestMapping("/sacred-places")
public class SacredPlaceController {
  private final PortalService service;
  private final PhotoStorageService storage;
  private static final Logger LOG = LoggerFactory.getLogger(SacredPlaceController.class);

  public SacredPlaceController(PortalService service, PhotoStorageService storage) {
    this.service = service;
    this.storage = storage;
  }

  private Long user(HttpSession session) {
    return (Long) session.getAttribute("loginUserId");
  }

  @GetMapping("/new")
  public String newPlace(HttpSession s, Model m) {
    if (user(s) == null) return "redirect:/login";
    m.addAttribute("form", new PlaceForm());
    preparePlace(null, m);
    return "place-form";
  }

  @GetMapping("/{id}")
  public String detail(@PathVariable("id") Long id, HttpSession s, Model m) {
    PlaceView p = service.place(id);
    m.addAttribute("place", p);
    m.addAttribute("locations", service.locations(id));
    m.addAttribute("photos", service.photos(id));
    m.addAttribute("canEdit", p.userId().equals(user(s)));
    return "place-detail";
  }

  @GetMapping("/{id}/edit")
  public String editPlace(@PathVariable("id") Long id, HttpSession s, Model m) {
    if (user(s) == null) return "redirect:/login";
    m.addAttribute("form", service.editPlace(id, user(s)));
    preparePlace(id, m);
    return "place-form";
  }

  @PostMapping
  public String createPlace(
      @ModelAttribute("form") PlaceForm f,
      BindingResult errors,
      @RequestParam(name = "photos", required = false) List<MultipartFile> photos,
      HttpSession s,
      Model m) {
    return savePlace(null, f, errors, photos, s, m);
  }

  @PostMapping("/{id}/edit")
  public String updatePlace(
      @PathVariable("id") Long id,
      @ModelAttribute("form") PlaceForm f,
      BindingResult errors,
      @RequestParam(name = "photos", required = false) List<MultipartFile> photos,
      HttpSession s,
      Model m) {
    return savePlace(id, f, errors, photos, s, m);
  }

  private String savePlace(
      Long id,
      PlaceForm f,
      BindingResult errors,
      List<MultipartFile> photos,
      HttpSession s,
      Model m) {
    if (user(s) == null) return "redirect:/login";
    if (id != null) service.requirePlaceOwner(id, user(s));
    List<String> uploaded = new ArrayList<>();
    try {
      if (errors.hasErrors()) throw new IllegalArgumentException("入力内容を確認してください。");
      List<MultipartFile> actual =
          photos == null ? List.of() : photos.stream().filter(p -> !p.isEmpty()).toList();
      if (actual.size() > 5) throw new IllegalArgumentException("写真は5枚以内で選んでください。");
      for (MultipartFile photo : actual) uploaded.add(storage.save(photo));
      Long saved = service.savePlace(id, user(s), f, uploaded);
      return "redirect:/sacred-places/" + saved;
    } catch (IllegalArgumentException | IOException e) {
      cleanup(uploaded);
      m.addAttribute("errorMessage", e instanceof IOException ? "写真を保存できませんでした。" : e.getMessage());
      preparePlace(id, m);
      return "place-form";
    } catch (RuntimeException e) {
      cleanup(uploaded);
      throw e;
    }
  }

  private void cleanup(List<String> urls) {
    for (String url : urls)
      try {
        storage.delete(url);
      } catch (IOException | RuntimeException e) {
        LOG.warn("未登録写真の削除に失敗しました", e);
      }
  }

  private void preparePlace(Long id, Model m) {
    m.addAttribute("postId", id);
    m.addAttribute("locations", service.allLocations());
    m.addAttribute("photos", id == null ? List.of() : service.photos(id));
  }

  @PostMapping("/{id}/delete")
  public String deletePlace(@PathVariable("id") Long id, HttpSession s) {
    if (user(s) == null) return "redirect:/login";
    service.deletePlace(id, user(s));
    return "redirect:/mypage";
  }
}