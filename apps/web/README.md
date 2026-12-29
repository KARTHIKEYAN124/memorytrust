# MemoryTrust Frontend

Production-ready Next.js dashboard for MemoryTrust - Secure AI Memory Infrastructure.

## Features

- **Dashboard**: Real-time metrics and system health monitoring
- **Memory Explorer**: Search, filter, and browse all memories with pagination
- **Memory Details**: Comprehensive view with provenance, versions, trust scores
- **Conflict Resolution**: Identify and resolve memory contradictions
- **Quarantine Management**: Review and decide on potentially harmful memories
- **Repair Center**: Monitor memory repair workflows and strategies
- **Knowledge Graph**: Interactive visualization of memory relationships
- **Agent Management**: Monitor and manage connected AI agents
- **Security Dashboard**: Track security incidents and threats
- **User Settings**: Customizable preferences and notifications
- **Real-time Updates**: Server-Sent Events for live data streaming
- **JWT Authentication**: Secure session management
- **Responsive Design**: Mobile-first UI with Tailwind CSS

## Tech Stack

- **Framework**: Next.js 14+ with React 18
- **Language**: TypeScript
- **Styling**: Tailwind CSS + Custom Components
- **Data Fetching**: TanStack Query (React Query)
- **API Client**: Axios with interceptors
- **Charts**: Recharts
- **State Management**: Zustand
- **Forms**: React Hook Form + Zod
- **Icons**: Lucide React
- **Animations**: Framer Motion
- **Date Handling**: date-fns

## Getting Started

### Prerequisites

- Node.js 18+ (20+ recommended)
- npm or yarn

### Installation

```bash
# Install dependencies
npm install

# Copy environment variables
cp .env.example .env.local

# Update API URL in .env.local
NEXT_PUBLIC_API_URL=http://localhost:8080
```

### Development

```bash
# Start development server
npm run dev

# Server runs at http://localhost:3000
```

### Building for Production

```bash
# Build optimized bundle
npm run build

# Start production server
npm start
```

### Type Checking

```bash
# Run TypeScript compiler
npm run type-check
```

### Linting and Formatting

```bash
# Check code quality
npm run lint

# Format code
npm run format

# Check formatting
npm run format:check
```

## Project Structure

```
src/
├── app/                      # Next.js app directory
│   ├── auth/                # Authentication pages
│   │   ├── login/
│   │   └── register/
│   ├── dashboard/           # Main dashboard
│   ├── memories/            # Memory management
│   │   └── [id]/           # Memory detail page
│   ├── conflicts/           # Conflict resolution
│   ├── quarantine/          # Quarantine management
│   ├── repair-center/       # Repair workflows
│   ├── memory-graph/        # Knowledge graph
│   ├── agents/              # Agent management
│   ├── security/            # Security dashboard
│   ├── settings/            # User settings
│   └── layout.tsx           # Root layout
├── components/
│   ├── ui/                  # Reusable UI components
│   │   ├── button.tsx
│   │   ├── input.tsx
│   │   ├── card.tsx
│   │   ├── badge.tsx
│   │   └── progress.tsx
│   ├── layout/
│   │   └── navbar.tsx       # Navigation bar
│   └── providers.tsx        # App providers
├── api/
│   ├── client.ts            # Axios client setup
│   └── hooks.ts             # React Query hooks
├── lib/
│   └── auth-context.tsx     # Authentication context
├── types/
│   └── index.ts             # TypeScript types
├── styles/
│   └── globals.css          # Global styles
└── utils/                   # Utility functions

```

## API Integration

The frontend integrates with MemoryTrust backend APIs:

### Authentication
- `POST /api/v1/auth/login` - Login user
- `POST /api/v1/auth/register` - Register user
- `GET /api/v1/auth/me` - Get current user

### Dashboard
- `GET /api/v1/dashboard/metrics` - Fetch dashboard metrics

### Memories
- `GET /api/v1/memories` - List memories
- `GET /api/v1/memories/{id}` - Get memory details
- `GET /api/v1/memories/search` - Search memories
- `POST /api/v1/memories` - Create memory
- `PUT /api/v1/memories/{id}` - Update memory
- `DELETE /api/v1/memories/{id}` - Delete memory
- `GET /api/v1/memories/quarantined` - Get quarantined memories
- `POST /api/v1/memories/{id}/quarantine-decision` - Make quarantine decision

### Conflicts
- `GET /api/v1/conflicts` - List conflicts
- `GET /api/v1/conflicts/{id}` - Get conflict details
- `POST /api/v1/conflicts/{id}/resolve` - Resolve conflict

### Repairs
- `GET /api/v1/repairs` - List repair workflows
- `GET /api/v1/repairs/{id}` - Get repair details
- `POST /api/v1/repairs` - Start repair workflow

### Knowledge Graph
- `GET /api/v1/knowledge-graph` - Fetch knowledge graph

### Agents
- `GET /api/v1/agents` - List agents
- `GET /api/v1/agents/{id}` - Get agent details
- `GET /api/v1/agents/{id}/activity` - Get agent activity
- `POST /api/v1/agents` - Create agent
- `PUT /api/v1/agents/{id}` - Update agent

### Security
- `GET /api/v1/security/incidents` - List security incidents
- `POST /api/v1/security/incidents/{id}/resolve` - Resolve incident

### Settings
- `GET /api/v1/settings` - Get user settings
- `PUT /api/v1/settings` - Update user settings

## Real-time Updates

The application supports Server-Sent Events (SSE) for real-time updates:

```
GET /api/v1/events?token=<jwt_token>
```

Configure SSE in environment variables:
```env
NEXT_PUBLIC_SSE_ENABLED=true
NEXT_PUBLIC_SSE_ENDPOINT=/api/v1/events
NEXT_PUBLIC_ENABLE_REAL_TIME=true
```

## Authentication

Authentication uses JWT tokens stored in HTTP-only cookies:

1. **Login**: POST credentials to `/api/v1/auth/login`
2. **Token Storage**: JWT stored in cookie `memorytrust_token`
3. **Auto-refresh**: Axios interceptors handle 401 responses
4. **Logout**: Clear cookie and redirect to login page

## UI Components

### Button
```tsx
<Button variant="primary" size="md" disabled={false}>
  Click me
</Button>
```

Variants: `primary`, `secondary`, `success`, `danger`, `warning`, `outline`, `ghost`

### Input
```tsx
<Input
  label="Email"
  type="email"
  error="Invalid email"
  required
/>
```

### Card
```tsx
<Card>
  <CardHeader>
    <CardTitle>Title</CardTitle>
    <CardDescription>Description</CardDescription>
  </CardHeader>
  <CardBody>Content</CardBody>
  <CardFooter>Footer</CardFooter>
</Card>
```

### Badge
```tsx
<Badge variant="success" size="sm">
  Active
</Badge>
```

### Progress
```tsx
<Progress value={75} max={100} variant="primary" />
```

## Environment Variables

### Required
- `NEXT_PUBLIC_API_URL` - Backend API URL
- `NEXT_PUBLIC_JWT_STORAGE_KEY` - Cookie name for JWT storage

### Optional
- `NEXT_PUBLIC_API_TIMEOUT` - API timeout in ms (default: 30000)
- `NEXT_PUBLIC_AUTH_ENABLED` - Enable auth (default: true)
- `NEXT_PUBLIC_ENABLE_MEMORY_GRAPH` - Enable graph (default: true)
- `NEXT_PUBLIC_ENABLE_REAL_TIME` - Enable SSE (default: true)
- `NEXT_PUBLIC_THEME` - Default theme (default: light)
- `NEXT_PUBLIC_PAGINATION_SIZE` - Items per page (default: 20)
- `NEXT_PUBLIC_SSE_ENABLED` - Enable SSE (default: true)

## Deployment

### Docker

```bash
# Build image
docker build -t memorytrust-web:latest .

# Run container
docker run -p 3000:3000 \
  -e NEXT_PUBLIC_API_URL=http://api:8080 \
  memorytrust-web:latest
```

### Production Checklist

- [ ] Environment variables configured
- [ ] API endpoint verified
- [ ] JWT token storage secured
- [ ] CORS configuration correct
- [ ] Security headers enabled
- [ ] Error boundaries configured
- [ ] Analytics configured
- [ ] Logging configured
- [ ] Performance optimized
- [ ] Accessibility tested

## Performance Optimization

- **Code Splitting**: Automatic per-page code splitting
- **Image Optimization**: Next.js Image component
- **CSS**: Tailwind CSS with PurgeCSS
- **Bundle Analysis**: Check with `npm run analyze` (requires plugin)
- **Caching**: React Query with 5-minute stale time
- **Lazy Loading**: Dynamic imports for heavy components

## Security

- **JWT Authentication**: Secure token-based auth
- **HTTPS Only**: All API calls via HTTPS in production
- **CSRF Protection**: Built-in Next.js protection
- **XSS Prevention**: React's built-in XSS protection
- **Content Security Policy**: Configured in headers
- **Environment Variables**: Secure secret management
- **SQL Injection**: Prevented by API layer
- **Input Validation**: Zod schema validation

## Troubleshooting

### API Connection Issues
- Verify `NEXT_PUBLIC_API_URL` is correct
- Check backend is running on specified port
- Look for CORS errors in browser console

### Authentication Failures
- Clear cookies: `localStorage.clear()`
- Check JWT token expiration
- Verify backend auth endpoint

### Performance Issues
- Check React Query DevTools (development only)
- Monitor network requests in DevTools
- Check bundle size: `npm run build`

## Contributing

1. Create feature branch
2. Follow TypeScript strict mode
3. Write tests for new features
4. Format code: `npm run format`
5. Lint code: `npm run lint`
6. Submit pull request

## License

Proprietary - MemoryTrust Project

## Support

For issues and questions:
1. Check documentation in `/docs`
2. Review API specification
3. Check CLAUDE.md for development guidelines
4. Create GitHub issue with details
