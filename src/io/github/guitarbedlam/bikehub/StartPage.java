package io.github.guitarbedlam.bikehub;

import android.net.Uri;

/** Where the hosted start page lives, and which links stay inside the web view. */
final class StartPage {
  static final String URL = "https://guitarbedlam.github.io/bike-hub/";
  static final String ORIGIN = "https://guitarbedlam.github.io";
  static final String PATH = "/bike-hub/";

  private StartPage() {}

  /** Only the start page itself may load inside the web view; everything else opens outside. */
  static boolean inside(String url) {
    try {
      Uri u = Uri.parse(url);
      return "https".equals(u.getScheme())
          && "guitarbedlam.github.io".equals(u.getHost())
          && u.getPort() == -1
          && u.getUserInfo() == null
          && u.getPath() != null
          && u.getPath().startsWith(PATH);
    } catch (Exception e) {
      return false;
    }
  }

  static boolean validPackage(String pkg) {
    return pkg != null && pkg.length() <= 200 && pkg.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+");
  }

  static boolean browsable(String url) {
    try {
      Uri u = Uri.parse(url);
      return "https".equals(u.getScheme()) && u.getHost() != null && u.getUserInfo() == null;
    } catch (Exception e) {
      return false;
    }
  }
}
