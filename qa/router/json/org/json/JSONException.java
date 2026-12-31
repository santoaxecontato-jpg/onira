package org.json;

/** Stand-in for org.json when its jar cannot be downloaded (Maven blocked). Only for the router tests. */
public class JSONException extends RuntimeException { public JSONException(String m) { super(m); } }
