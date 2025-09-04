package com.dtdat.httpserver

import android.util.Log
import fi.iki.elonen.NanoHTTPD
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.net.URLConnection
import java.net.URLEncoder
import kotlin.math.log

//class AndroidWebServer : NanoHTTPD {
//    constructor(port: Int) : super(port)
//
//    constructor(hostname: String?, port: Int) : super(hostname, port)
//
//    public override fun serve(session: IHTTPSession): Response {
//
//    }
//}

class AndroidWebServer(private val rootDir: File) : NanoHTTPD(8080) {
    var TAG = "AndroidWebServer"

    @Throws(IOException::class)
    override fun serve(session: IHTTPSession): Response {
        val uri = session.uri
        val file = File(rootDir, uri)

        if (file.isDirectory) {
            Log.d(TAG, "serve directory:" + file.toString())
            if (!uri.endsWith("/")) {
                val redirectUri = "$uri/"
                val response = newFixedLengthResponse(Response.Status.REDIRECT, MIME_HTML, "Redirecting...")
                response.addHeader("Location", redirectUri)
                return response
            }
            return serveDirectory(file, uri)
        }

        if (file.exists() && file.canRead() && file.isFile) {
            try {
                Log.d(TAG, "server file: " + file.toString())
                val mimeType = getMimeType(file.name)
                val inputStream = FileInputStream(file)
                return newFixedLengthResponse(Response.Status.OK, mimeType, inputStream, file.length())
            } catch (ioe: IOException) {
                Log.d(TAG, "Error serving file: " + ioe.message)
                return newFixedLengthResponse(Response.Status.INTERNAL_ERROR, MIME_PLAINTEXT, "Error serving file: " + ioe.message)
            }
        }

        return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "404 Not Found: $uri")
    }

    private fun serveDirectory(directory: File, uri: String): Response {
        Log.d(TAG, "serveDirectory: " + uri)
        val sb = StringBuilder()
        sb.append("<!DOCTYPE html><html><head><title>Directory Listing</title></head><body>")
        sb.append("<h1>Directory Listing of ").append(uri).append("</h1>")
        sb.append("<ul>")

        if (uri != "/") {
            sb.append("<li><a href=\"..\">.. (Parent Directory)</a></li>")
        }

        directory.listFiles()?.forEach { item ->
            val itemName = URLEncoder.encode(item.name, "UTF-8")
            val itemUri = uri + itemName + if (item.isDirectory) "/" else ""
            sb.append("<li><a href=\"$itemUri\">")
            sb.append(item.name).append(if (item.isDirectory) "/" else "")
            sb.append("</a></li>")
        }

        sb.append("</ul></body></html>")
        return newFixedLengthResponse(Response.Status.OK, "text/html", sb.toString())
    }

    private fun getMimeType(fileName: String): String {
        val mimeType = URLConnection.guessContentTypeFromName(fileName)
        return mimeType ?: "application/octet-stream"
    }
}