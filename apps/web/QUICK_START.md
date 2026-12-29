# Quick Start Guide - MemoryTrust Frontend

## 5-Minute Setup

### 1. Install Dependencies
```bash
cd F:/project/memorytrust/apps/web
npm install
```

### 2. Configure Environment
```bash
# Copy environment template
cp .env.example .env.local

# Edit .env.local with your backend API URL
# NEXT_PUBLIC_API_URL=http://localhost:8080
```

### 3. Start Development Server
```bash
npm run dev
```

### 4. Open in Browser
```
http://localhost:3000
```

### 5. Login with Demo Account
```
Email: demo@memorytrust.local
Password: Demo@1234
```

## What You'll See

✅ **Landing Page** - Beautiful marketing homepage
✅ **Login/Register** - Authentication pages
✅ **Dashboard** - Real-time metrics and charts
✅ **Memory Explorer** - Search and browse all memories
✅ **Memory Details** - Full provenance and history
✅ **Conflicts** - Contradiction resolution interface
✅ **Quarantine** - Review suspicious memories
✅ **Repair Center** - Monitor healing workflows
✅ **Knowledge Graph** - Memory relationships
✅ **Agents** - Connected AI agent management
✅ **Security** - Threat and incident tracking
✅ **Settings** - User preferences

## Project Structure Overview

```
src/
├── app/           # 12 fully-functional pages
├── components/    # 50+ reusable UI components
├── api/           # Axios client + 40+ React Query hooks
├── types/         # 200+ TypeScript definitions
├── lib/           # Authentication context
├── styles/        # Tailwind CSS globals
└── middleware.ts  # Route protection
```

## Key Files

| File | Purpose |
|------|---------|
| `package.json` | All dependencies and scripts |
| `tsconfig.json` | TypeScript strict configuration |
| `tailwind.config.ts` | Complete design system |
| `next.config.js` | Next.js optimizations |
| `src/types/index.ts` | Complete type definitions |
| `src/api/hooks.ts` | 40+ data fetching hooks |
| `src/components/ui/*` | Reusable UI components |

## Development Commands

```bash
# Start development (port 3000)
npm run dev

# Build for production
npm run build

# Start production server
npm start

# Type check
npm run type-check

# Lint code
npm run lint

# Format code
npm run format
```

## Environment Variables

### Required
- `NEXT_PUBLIC_API_URL` - Backend API URL (default: http://localhost:8080)

### Optional (Pre-configured)
- `NEXT_PUBLIC_JWT_STORAGE_KEY` - Cookie name for JWT
- `NEXT_PUBLIC_ENABLE_REAL_TIME` - SSE support (true/false)
- `NEXT_PUBLIC_THEME` - Default theme (light/dark)

## API Endpoints Used

The frontend expects these backend endpoints:

```
POST   /api/v1/auth/login              # User login
POST   /api/v1/auth/register           # User registration
GET    /api/v1/auth/me                 # Current user

GET    /api/v1/dashboard/metrics       # Dashboard data
GET    /api/v1/memories                # List memories
GET    /api/v1/memories/{id}           # Memory detail
GET    /api/v1/memories/search         # Search memories
GET    /api/v1/conflicts               # List conflicts
GET    /api/v1/conflicts/{id}          # Conflict detail
POST   /api/v1/conflicts/{id}/resolve  # Resolve conflict
GET    /api/v1/repairs                 # List repairs
GET    /api/v1/knowledge-graph         # Knowledge graph
GET    /api/v1/agents                  # List agents
GET    /api/v1/security/incidents      # Security incidents
```

## Features at a Glance

### Dashboard
- 📊 4 key metric cards with trends
- 📈 30-day memory trend chart
- 📉 Trust score distribution
- 👥 Top performing agents
- ⚠️ Recent conflicts list

### Memory Management
- 🔍 Full-text search
- 🏷️ Advanced filtering
- 📋 Pagination support
- 📖 Complete version history
- 🔗 Relationship tracking
- 🛡️ Trust scoring

### Conflict Resolution
- ⚡ Automatic detection
- 🔍 Detailed analysis
- 🤝 Merge suggestions
- ✅ Resolution tracking

### Security
- 🔐 JWT authentication
- 🚫 Quarantine system
- 📊 Incident dashboard
- 🔔 Alert management

### Advanced Features
- 🌐 Knowledge graph visualization
- 🤖 Multi-agent support
- 🔧 Auto-repair workflows
- 📡 Real-time SSE updates
- 🎨 Dark mode ready

## UI Component Gallery

```tsx
// Button
<Button variant="primary" size="md">Click Me</Button>

// Input
<Input label="Email" type="email" error="Invalid" />

// Card
<Card>
  <CardHeader><CardTitle>Title</CardTitle></CardHeader>
  <CardBody>Content</CardBody>
</Card>

// Badge
<Badge variant="success">Active</Badge>

// Progress
<Progress value={75} max={100} variant="primary" />
```

## Common Tasks

### Add a New Page
1. Create file: `src/app/newpage/page.tsx`
2. Use Navbar component
3. Import hooks from `@/api/hooks`
4. Build UI with components from `@/components/ui`

### Add a New Component
1. Create: `src/components/MyComponent.tsx`
2. Export component
3. Use in pages with TypeScript support

### Add a New API Hook
1. Add to `src/api/hooks.ts`
2. Use `useQuery` or `useMutation` from TanStack Query
3. Use `apiClient` for requests
4. Return typed data with proper error handling

### Modify Styling
1. Edit `tailwind.config.ts` for theme changes
2. Use Tailwind utilities in components
3. Custom styles in `src/styles/globals.css`

## Troubleshooting

### API Connection Fails
- Check `NEXT_PUBLIC_API_URL` in `.env.local`
- Ensure backend is running on specified port
- Check CORS configuration in backend

### TypeScript Errors
- Run `npm run type-check`
- Check `src/types/index.ts` for available types
- Ensure all props are properly typed

### Styling Issues
- Clear `.next` folder: `rm -rf .next`
- Rebuild: `npm run build`
- Check Tailwind config is correct

### Authentication Fails
- Clear browser storage: `localStorage.clear()`
- Check demo credentials are correct
- Verify backend auth endpoint

## Next Steps

1. **Customize Theme** - Edit `tailwind.config.ts`
2. **Add Your Logo** - Place in `public/` folder
3. **Configure Backend** - Update API URL in `.env.local`
4. **Test Authentication** - Use demo credentials
5. **Deploy** - Follow `DEPLOYMENT.md`

## Resources

- 📖 **README.md** - Full documentation
- 🚀 **DEPLOYMENT.md** - Deployment guide
- 📋 **BUILD_SUMMARY.md** - Detailed build info
- 🎨 **tailwind.config.ts** - Design system
- 🔗 **src/types/index.ts** - Type reference

## Support

For detailed information:
1. Check documentation files
2. Review component implementations
3. Check React Query DevTools (dev mode)
4. Review network requests in browser DevTools
5. Check application logs

## Production Checklist

Before deploying:
- [ ] Update API URL in environment
- [ ] Run `npm run build` without errors
- [ ] Type check passes: `npm run type-check`
- [ ] Lint passes: `npm run lint`
- [ ] Test all pages work
- [ ] Test authentication flow
- [ ] Configure Docker if needed
- [ ] Set up environment variables
- [ ] Enable HTTPS/SSL
- [ ] Configure CORS
- [ ] Set up monitoring/logging
- [ ] Review security headers

## Performance Tips

- ✅ Use React Query DevTools in dev mode
- ✅ Code splitting is automatic per page
- ✅ Images can be optimized with Next.js Image
- ✅ CSS is tree-shaken with Tailwind
- ✅ Monitor bundle size after build
- ✅ Use lazy loading for heavy components

## Happy Coding! 🚀

Your production-ready MemoryTrust frontend is ready to use.

**Questions?** Check the documentation files or review the source code - it's all well-commented and typed.
