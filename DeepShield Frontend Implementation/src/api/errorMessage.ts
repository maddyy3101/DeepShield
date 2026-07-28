import axios from 'axios';

export function getErrorMessage(error: unknown): string {
  if (axios.isAxiosError(error)) {
    if (!error.response) {
      return "Can't reach the server. Check your connection and try again.";
    }

    const status = error.response.status;
    if (status === 401) {
      return 'Your session expired. Please log in again.';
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
