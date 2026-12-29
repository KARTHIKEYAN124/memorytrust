"""
Exception classes for the MemoryTrust SDK.
"""


class MemoryTrustError(Exception):
    """Base exception for all MemoryTrust SDK errors."""

    def __init__(self, message: str, code: str | None = None):
        """
        Initialize the exception.

        Args:
            message: The error message.
            code: Optional error code from the API.
        """
        self.message = message
        self.code = code
        super().__init__(message)


class APIError(MemoryTrustError):
    """Exception raised for API communication errors."""

    def __init__(
        self,
        message: str,
        status_code: int | None = None,
        response_body: str | None = None,
    ):
        """
        Initialize the API error.

        Args:
            message: The error message.
            status_code: HTTP status code from the response.
            response_body: The response body from the API.
        """
        self.status_code = status_code
        self.response_body = response_body
        super().__init__(message, code=str(status_code) if status_code else None)


class ValidationError(MemoryTrustError):
    """Exception raised for validation errors."""

    def __init__(self, message: str, field: str | None = None):
        """
        Initialize the validation error.

        Args:
            message: The error message.
            field: The field that failed validation.
        """
        self.field = field
        super().__init__(message, code="VALIDATION_ERROR")


class NotFoundError(APIError):
    """Exception raised when a resource is not found."""

    def __init__(self, resource_type: str, resource_id: str):
        """
        Initialize the not found error.

        Args:
            resource_type: The type of resource that was not found.
            resource_id: The ID of the resource that was not found.
        """
        self.resource_type = resource_type
        self.resource_id = resource_id
        message = f"{resource_type} with ID '{resource_id}' not found"
        super().__init__(message, status_code=404)


class ConflictError(MemoryTrustError):
    """Exception raised when a memory conflict is detected."""

    def __init__(
        self,
        message: str,
        conflict_id: str | None = None,
        affected_memories: list[str] | None = None,
    ):
        """
        Initialize the conflict error.

        Args:
            message: The error message.
            conflict_id: The ID of the conflict report.
            affected_memories: List of memory IDs involved in the conflict.
        """
        self.conflict_id = conflict_id
        self.affected_memories = affected_memories or []
        super().__init__(message, code="CONFLICT_DETECTED")


class RateLimitError(APIError):
    """Exception raised when rate limit is exceeded."""

    def __init__(self, message: str, retry_after: int | None = None):
        """
        Initialize the rate limit error.

        Args:
            message: The error message.
            retry_after: Number of seconds to wait before retrying.
        """
        self.retry_after = retry_after
        super().__init__(message, status_code=429)


class TimeoutError(APIError):
    """Exception raised when an API request times out."""

    def __init__(self, message: str, timeout_seconds: float):
        """
        Initialize the timeout error.

        Args:
            message: The error message.
            timeout_seconds: The timeout value that was exceeded.
        """
        self.timeout_seconds = timeout_seconds
        super().__init__(message, status_code=408)
