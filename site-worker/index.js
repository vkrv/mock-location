export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (url.pathname !== "/assets/fgs-demo.mp4" || (request.method !== "GET" && request.method !== "HEAD")) {
      return env.ASSETS.fetch(request);
    }

    const assetRequest = new Request(request);
    assetRequest.headers.delete("Range");
    assetRequest.headers.delete("If-Range");
    const response = await env.ASSETS.fetch(assetRequest);
    if (response.status !== 200) return response;

    const headers = new Headers(response.headers);
    headers.set("Content-Type", "video/mp4");
    headers.set("Accept-Ranges", "bytes");

    const range = request.headers.get("Range");
    const ifRange = request.headers.get("If-Range");
    const etag = headers.get("ETag");
    if (request.method === "HEAD" || !range || (ifRange && ifRange !== etag)) {
      return new Response(request.method === "HEAD" ? null : response.body, {
        status: response.status,
        headers
      });
    }

    const match = /^bytes=(\d*)-(\d*)$/i.exec(range.trim());
    if (!match || (match[1] === "" && match[2] === "")) {
      return new Response(response.body, { status: response.status, headers });
    }

    const body = new Uint8Array(await response.arrayBuffer());
    const size = body.byteLength;
    let start, end;
    if (match[1] === "") {
      const suffix = Number(match[2]);
      start = Math.max(0, size - suffix);
      end = size - 1;
    } else {
      start = Number(match[1]);
      end = match[2] === "" ? size - 1 : Math.min(Number(match[2]), size - 1);
    }

    headers.delete("Content-Encoding");
    if (start >= size || start > end) {
      headers.set("Content-Range", "bytes */" + size);
      headers.set("Content-Length", "0");
      return new Response(null, { status: 416, headers });
    }

    headers.set("Content-Range", "bytes " + start + "-" + end + "/" + size);
    headers.set("Content-Length", String(end - start + 1));
    return new Response(body.slice(start, end + 1), { status: 206, headers });
  }
};
