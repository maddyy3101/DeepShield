import axios from 'axios';

type ApiErrorBody = { message?: unknown };

function friendlyApiMessage(message: string): string {
  const normalized = message.trim().toLowerCase();
  if (normalized === 'invalid credentials') {
    return 'Email or password is incorrect.';
  }
  if (normalized.includes('email is already registered')) {
    return 'An account with this email already exists. Please sign in instead.';
  }
  if (normalized.includes('password: size must be between 8 and 128')) {
    return 'Password must be between 8 and 128 characters.';
  }
  if (normalized.includes('password: must not be blank')) {
    return 'Please enter your password.';
  }
  if (normalized.includes('email: must be a well-formed email address')) {
    return 'Please enter a valid email address.';
  }
  if (normalized.includes('email: must not be blank')) {
    return 'Please enter your email address.';
  }
  if (normalized.includes('name: must not be blank')) {
    return 'Please enter your full name.';
  }
  if (normalized.includes('current password is incorrect')) {
    return 'Your current password is incorrect.';
  }
  if (normalized.includes('invalid or expired reset token')) {
    return 'This password reset link is invalid or has expired.';
  }
  if (normalized.includes('invalid refresh token')) {
    return 'Your session has expired. Please sign in again.';
  }
  return message;
}

export function getErrorMessage(error: unknown): string {
  if (axios.isAxiosError(error)) {
    if (!error.response) {
      return "Can't reach the server. Check your connection and try again.";
    }

    const status = error.response.status;
    const data = error.response.data as ApiErrorBody | undefined;
    if (typeof data?.message === 'string' && data.message.trim()) {
      return friendlyApiMessage(data.message);
    }
    if (status === 401) {
      return 'Email or password is incorrect.';
    }
    if (status === 403) {
      return "You don't have permission to do this.";
    }
    if (status === 413) {
      return 'That file is too large to upload.';
    }
    if (status === 429) {
      return 'Too many attempts. Please wait a minute and try again.';
    }
    if (status >= 500) {
      return 'Something went wrong on our end. Please try again shortly.';
    }
  }

  if (error instanceof Error && error.message) {
    if (error.message.includes('Network Error') || error.message.includes('ECONNREFUSED')) {
      return "Can't reach the server. Check your connection and try again.";
    }
  }

  return 'Something went wrong. Please try again.';
}
