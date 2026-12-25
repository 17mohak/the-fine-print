// The service's API. Every failure becomes a Problem with words a reader can use.

export class Problem extends Error {
  constructor(code, title, detail, traceId) {
    super(title);
    Object.assign(this, { code, title, detail, traceId });
  }
}

const OFFLINE = () => new Problem('OFFLINE', 'The service cannot be reached',
  'Check your internet connection, then try again.');

async function failure(response) {
  try {
    const p = await response.json();
    if (p.title) return new Problem(p.code, p.title, p.detail, p.traceId);
  } catch { /* not a problem document */ }
  return new Problem('UNKNOWN', 'The service did not answer as expected', 'Please try again in a minute.');
}

async function call(method, path, body) {
  let response;
  try {
    response = await fetch(`/api/v1${path}`, {
      method,
      headers: { 'X-Fine-Print': '1', ...(body && { 'Content-Type': 'application/json' }) },
      body: body && JSON.stringify(body),
    });
  } catch {
    throw OFFLINE();
  }
  if (!response.ok) throw await failure(response);
  return response.status === 204 ? null : response.json();
}

const doc = id => `/documents/${encodeURIComponent(id)}`;

export const api = {
  workspace: () => call('GET', '/workspace'),
  end: () => call('DELETE', '/workspace'),
  status: id => call('GET', doc(id)),
  remove: id => call('DELETE', doc(id)),
  content: id => call('GET', `${doc(id)}/content`),
  analysis: id => call('GET', `${doc(id)}/analysis`),
  search: (id, query) => call('POST', `${doc(id)}/search`, { query }),
  checkQuote: (id, quote) => call('POST', `${doc(id)}/check-quote`, { quote }),
  askModel: id => call('POST', `${doc(id)}/model-review`, { consent: true }),
  pageImage: (id, page) => `/api/v1${doc(id)}/pages/${page}/image`,

  /** Sends the file itself. XMLHttpRequest, because fetch cannot report how much has been sent. */
  upload(file, progress) {
    const request = new XMLHttpRequest();
    const done = new Promise((resolve, reject) => {
      request.open('POST', '/api/v1/documents');
      request.setRequestHeader('X-Fine-Print', '1');
      request.setRequestHeader('Content-Type', 'application/pdf');
      request.setRequestHeader('X-File-Name', encodeURIComponent(file.name).slice(0, 2000).replace(/%[^%]{0,1}$/, ''));
      request.upload.onprogress = e => e.lengthComputable && progress(e.loaded / e.total);
      request.onerror = () => reject(OFFLINE());
      request.onabort = () => reject(new Problem('STOPPED', 'The upload was stopped', 'Nothing was kept.'));
      request.onload = async () => {
        const response = new Response(request.responseText || '{}', { status: request.status });
        if (response.ok) resolve(await response.json());
        else reject(await failure(response));
      };
      request.send(file);
    });
    return { done, stop: () => request.abort() };
  },
};
