package android.net;
public class ConnectivityManager { public static class NetworkCallback { public void onAvailable(Network n) {} public void onLost(Network n) {} public void onLinkPropertiesChanged(Network n, LinkProperties l) {} }
  public Network n = new Network(); public NetworkCallback cb; public String ip = "192.168.0.2";
  public void registerNetworkCallback(NetworkRequest r, NetworkCallback c) { cb = c; if (n != null) { c.onAvailable(n); c.onLinkPropertiesChanged(n, getLinkProperties(n)); } } public void unregisterNetworkCallback(NetworkCallback c) { if (cb != c) throw new IllegalArgumentException(); cb = null; }
  public Network getActiveNetwork() { return n; } public NetworkCapabilities getNetworkCapabilities(Network n) { return new NetworkCapabilities(); }
  public LinkProperties getLinkProperties(Network n) { LinkProperties l = new LinkProperties(); try { l.l.add(new LinkAddress(java.net.InetAddress.getByName(ip))); } catch (java.io.IOException e) { throw new IllegalStateException(e); } return l; }
  public void lose() { Network x = n; n = null; if (cb != null) cb.onLost(x); } public void back() { n = new Network(); if (cb != null) { cb.onAvailable(n); cb.onLinkPropertiesChanged(n, getLinkProperties(n)); } } }
