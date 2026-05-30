export function getApiError(error, fallback = 'Something went wrong') {
  if (error?.message === 'JWT expired') {
    return 'Your session expired. Please sign in again.';
  }
  return error?.response?.data?.message || error?.message || fallback;
}
