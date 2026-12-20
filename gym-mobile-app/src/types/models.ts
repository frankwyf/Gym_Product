export type Slide = {
  id?: number
  image?: string
  profile?: string
  title?: string
  [key: string]: unknown
}

export type Notice = {
  nid?: number
  title?: string
  content?: string
  [key: string]: unknown
}

export type Coach = {
  cid?: number
  cname?: string
  profile?: string
  phone?: string
  [key: string]: unknown
}

export type Facility = {
  fid?: number
  fname?: string
  profile?: string
  location?: string
  description?: string
  [key: string]: unknown
}

export type Course = {
  couid?: number
  description?: string
  cid?: number
  id?: number
  name?: string
  cname?: string
  profile?: string
  type?: string
  price?: number
  time?: string
  cover?: string
  courseFacility?: number
  courseVenue?: number
  [key: string]: unknown
}

export type Venue = {
  vid?: number
  vname?: string
  price?: number
  profile?: string
  capacity?: number
  description?: string
  venue?: Venue
  [key: string]: unknown
}

export type Post = {
  pid?: number
  title?: string
  content?: string
  media?: string
  type?: string
  [key: string]: unknown
}

export type Comment = {
  id?: number
  content?: string
  [key: string]: unknown
}

export type CustomerProfile = {
  username?: string
  membership?: string
  profile?: string
  [key: string]: unknown
}

export type Account = {
  aid?: number
  balance?: number
  method?: string
  isActive?: boolean
  active?: boolean
  [key: string]: unknown
}

export type BookingQuote = { requestId: string; amount: number; venueName: string }
export type PendingBooking = {
  requestId: string
  venueId: number
  date: string
  period: number
  accountId: number
  expectedAmount: number
}

export type CartItem = {
  date?: string
  facility?: number
  venue?: number
  period?: number
  amount?: number
  type?: string
  pic?: string
  name?: string
  price?: number
  active?: boolean
}

export type SearchResult = {
  facilities: Facility[]
  venues: Venue[]
  courses: Course[]
}

export type ShippingAddress = {
  id: number
  linkMan: string
  mobile: string
  address: string
  code?: string
  isDefault?: boolean
}

export type CommunityEntry = { id: number; content: string; status: string; mine: boolean }
