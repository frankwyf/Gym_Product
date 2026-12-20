import { apiRequest } from './client'
import type { Account, CommunityEntry, BookingQuote, PendingBooking, CartItem, Coach, Course, CustomerProfile, Facility, Notice, SearchResult, Slide, Venue } from '../types/models'

type ApiEnvelope<T> = {
  code: number
  data: T
  msg?: string
  captchaOnOff?: boolean
  img?: string
  uuid?: string
}

export const gymApi = {
  login: (username: string, password: string) =>
    apiRequest<ApiEnvelope<{ token: string }>>('loginCus/login', {
      method: 'POST',
      body: JSON.stringify({ username, password })
    }),
  requestDeletion: (token: string, password: string) => apiRequest<ApiEnvelope<string>>('mobile/v1/auth/deletion-request', {
    method: 'POST', body: JSON.stringify({ password })
  }, token),
  logout: (token: string) => apiRequest<ApiEnvelope<unknown>>('loginCus/logout', { method: 'GET' }, token),
  homeSlides: () => apiRequest<ApiEnvelope<Slide[]>>('until/homeslides'),
  notices: () => apiRequest<ApiEnvelope<Notice[]>>('until/notices'),
  facilities: () => apiRequest<ApiEnvelope<Facility[]>>('until/facilities'),
  coaches: () => apiRequest<ApiEnvelope<Coach[]>>('until/coaches'),
  courseSlides: () => apiRequest<ApiEnvelope<Slide[]>>('until/courseSlides'),
  allCourses: () => apiRequest<ApiEnvelope<Course[]>>('until/allCourses'),
  search: (term: string) => apiRequest<ApiEnvelope<SearchResult>>(`until/search?name=${encodeURIComponent(term)}`),
  specificCourse: (courseId: number) => apiRequest<ApiEnvelope<{ course: Course; coach?: Coach; content?: string }>>(`until/specificCourse?courseID=${courseId}`),
  specificFacility: (facilityId: number) => apiRequest<ApiEnvelope<Facility>>(`until/specificFacility?facilityID=${facilityId}`),
  venuesInfoByFacility: (facilityId: number) => apiRequest<ApiEnvelope<Venue[]>>(`until/venuesInfo?facilityID=${facilityId}`),
  allVenues: () => apiRequest<ApiEnvelope<Facility[]>>('until/facilities'),
  venueById: (vid: number) => apiRequest<ApiEnvelope<Array<{ venue: Venue; date: string; cap: number[] }>>>(`venue/getById?vid=${vid}`),
  communityFeed: (token: string) => apiRequest<ApiEnvelope<CommunityEntry[]>>('mobile/v1/community', {}, token),
  blockedAuthors: (token: string) => apiRequest<ApiEnvelope<number[]>>('mobile/v1/community/blocked', {}, token),
  createCommunityPost: (token: string, content: string) => apiRequest<ApiEnvelope<number>>('mobile/v1/community', {
    method: 'POST', body: JSON.stringify({ content })
  }, token),
  reportPost: (token: string, id: number, reason: 'abuse' | 'spam' | 'other') => apiRequest<ApiEnvelope<string>>(
    'mobile/v1/community/' + id + '/report', { method: 'POST', body: JSON.stringify({ reason }) }, token),
  blockPost: (token: string, id: number) => apiRequest<ApiEnvelope<string>>(
    'mobile/v1/community/' + id + '/block', { method: 'POST' }, token),
  unblockAuthor: (token: string, id: number) => apiRequest<ApiEnvelope<string>>(
    'mobile/v1/community/blocked/' + id, { method: 'DELETE' }, token),
  accounts: (token: string) => apiRequest<ApiEnvelope<Account[]>>('account/page', { method: 'GET' }, token),
  customerInfo: (token: string) => apiRequest<ApiEnvelope<{ customer: CustomerProfile }>>('customer/CheckInformation', { method: 'GET' }, token),
  quoteBooking: (token: string, venueId: number, date: string, period: number) =>
    apiRequest<ApiEnvelope<BookingQuote>>('mobile/v1/bookings/quote', {
      method: 'POST', body: JSON.stringify({ venueId, date, period })
    }, token),
  book: (token: string, booking: PendingBooking) =>
    apiRequest<ApiEnvelope<{ reservationId: number; billId: number; amount: number }>>('mobile/v1/bookings', {
      method: 'POST', body: JSON.stringify(booking)
    }, token),
  paidReservations: (token: string) => apiRequest<ApiEnvelope<CartItem[]>>('reservation/getPaid', { method: 'GET' }, token),
  bills: (token: string) => apiRequest<ApiEnvelope<unknown[]>>('bill/showall', { method: 'GET' }, token),
  userId: (token: string) => apiRequest<ApiEnvelope<number>>('customer/getuid', { method: 'GET' }, token),
  requestCode: (purpose: 'REGISTER' | 'RESET', username: string, email: string) =>
    apiRequest<ApiEnvelope<string>>('mobile/v1/auth/code', {
      method: 'POST', body: JSON.stringify({ purpose, username, email })
    }),
  register: (payload: { firstName: string; lastName: string; username: string; email: string; password: string; code: string }) =>
    apiRequest<ApiEnvelope<string>>('mobile/v1/auth/register', {
      method: 'POST', body: JSON.stringify(payload)
    }),
  resetPassword: (username: string, email: string, password: string, code: string) =>
    apiRequest<ApiEnvelope<string>>('mobile/v1/auth/reset', {
      method: 'POST', body: JSON.stringify({ username, email, password, code })
    })
}
