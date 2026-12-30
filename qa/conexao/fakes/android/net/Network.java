package android.net;
public class Network { public java.net.URLConnection openConnection(java.net.URL u, java.net.Proxy p) throws java.io.IOException { return u.openConnection(p); } public javax.net.SocketFactory getSocketFactory() { return javax.net.SocketFactory.getDefault(); } }
