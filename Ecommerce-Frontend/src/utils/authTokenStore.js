let inMemoryAccessToken = null;
let authFailureHandler = null;

export function getAccessToken() {
  return inMemoryAccessToken;
}

export function setAccessToken(token) {
  inMemoryAccessToken = token || null;
}

export function clearAccessToken() {
  inMemoryAccessToken = null;
}

export function registerAuthFailureHandler(handler) {
  authFailureHandler = handler;
}

export function notifyAuthFailure() {
  if (typeof authFailureHandler === "function") {
    authFailureHandler();
  }
}
