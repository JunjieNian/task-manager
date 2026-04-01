export function isHandledRequestError(error) {
  if (!error || typeof error !== 'object') {
    return false
  }

  if (Object.prototype.hasOwnProperty.call(error, 'code')) {
    return true
  }

  const responseData = error.response?.data
  return Boolean(responseData && typeof responseData === 'object' && 'code' in responseData)
}

export function shouldShowNetworkError(error) {
  return !isHandledRequestError(error)
}
