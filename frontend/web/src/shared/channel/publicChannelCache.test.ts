import { invalidatePublicChannelQueries, PUBLIC_CHANNEL_QUERY_ROOTS } from './publicChannelCache'

it('invalidates every public channel and home query root', async () => {
  const keys: unknown[] = []
  await invalidatePublicChannelQueries({ invalidateQueries: ({ queryKey }) => { keys.push(queryKey[0]) } })
  expect(keys).toEqual([...PUBLIC_CHANNEL_QUERY_ROOTS])
  expect(keys).toEqual(expect.arrayContaining(['home-channels', 'channels-public', 'public-channels', 'public-channel']))
})
