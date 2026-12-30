import { NextResponse } from 'next/server';
import type { NextRequest } from 'next/server';

export function proxy(request: NextRequest) {
  const { pathname } = request.nextUrl;

  if (process.env.NEXT_PUBLIC_DEMO_ONLY === 'true') {
    return pathname === '/' ? NextResponse.next() : NextResponse.redirect(new URL('/#demo', request.url));
  }

  const isSpringApi = Boolean(process.env.NEXT_PUBLIC_API_URL);

  // Public routes that don't require authentication
  const publicRoutes = ['/', '/auth/login', '/auth/register'];

  // Check if user is authenticated
  const token = request.cookies.get(process.env.NEXT_PUBLIC_JWT_STORAGE_KEY || 'memorytrust_token');

  // Allow public routes
  if (publicRoutes.includes(pathname)) {
    // If already authenticated, redirect to dashboard
    if (isSpringApi && token && pathname === '/') {
      return NextResponse.redirect(new URL('/dashboard', request.url));
    }
    return NextResponse.next();
  }

  // Protect private routes
  if (isSpringApi && !token) {
    // If not authenticated, redirect to login
    return NextResponse.redirect(new URL('/auth/login', request.url));
  }

  return NextResponse.next();
}

// Configure which routes to apply middleware to
export const config = {
  matcher: [
    /*
     * Match all request paths except for the ones starting with:
     * - api (API routes)
     * - _next/static (static files)
     * - _next/image (image optimization files)
     * - favicon.ico (favicon file)
     */
    '/((?!api|_next/static|_next/image|favicon.ico).*)',
  ],
};
